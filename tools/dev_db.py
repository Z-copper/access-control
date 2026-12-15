"""第五阶段：本地隔离 MySQL 开发库管理。

为什么不用本机已安装的 MySQL80 服务：该服务的 root 口令未知，属于既有环境，
本项目不修改它。这里启动一个只监听 127.0.0.1、使用项目内临时数据目录的独立实例，
用于搭建阶段与后续模块开发的测试库；数据目录可随时删除重建。

用法（在 campus-space 目录下）：
    python tools/dev_db.py start       # 启动实例（如未初始化则初始化）并建库建表
    python tools/dev_db.py status      # 查看实例状态与表数量
    python tools/dev_db.py apply       # 在运行中的实例上重建库并重放建表脚本
    python tools/dev_db.py stop        # 停止实例
    python tools/dev_db.py reset       # 停止并删除数据目录（会丢失测试数据）

默认端口 3307，可用 --port 覆盖；数据目录可用 --data-dir 覆盖。
所有命令都不会访问 3306 上的既有数据库。
"""

from __future__ import annotations

import argparse
import json
import os
import socket
import subprocess
import sys
import time
from pathlib import Path

PROJECT = Path(__file__).resolve().parent.parent
# 实测：本机 mysqld 8.0.41 在含中文的 --datadir 上会静默退出（返回码 1、无任何日志输出），
# 因此数据目录默认放在纯 ASCII 的用户本地目录，而不是项目目录（项目路径含中文）。
LOCAL_ROOT = Path(os.environ.get('LOCALAPPDATA', str(Path.home()))) / 'campus-space'
DEFAULT_DATA_DIR = LOCAL_ROOT / 'mysql-data'
DEFAULT_LOG = LOCAL_ROOT / 'mysql-server.log'
STATE_FILE = LOCAL_ROOT / 'mysql-state.json'
SCHEMA_DIR = PROJECT / 'backend' / 'src' / 'main' / 'resources' / 'db'
DB_NAME = 'campus_space'
DEFAULT_PORT = 3307
MYSQL_BASE_CANDIDATES = [
    Path(r'C:\Program Files\MySQL\MySQL Server 8.0'),
    Path(r'C:\Program Files\MySQL\MySQL Server 8.4'),
]


def reconfigure_stdio() -> None:
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding='utf-8')  # type: ignore[attr-defined]
        except (AttributeError, ValueError):
            pass


def mysql_base() -> Path:
    for candidate in MYSQL_BASE_CANDIDATES:
        if (candidate / 'bin' / 'mysqld.exe').is_file():
            return candidate
    raise SystemExit('未找到 MySQL 8 安装目录，请用 --mysql-base 指定，例如 '
                     r'"C:\Program Files\MySQL\MySQL Server 8.0"')


def binaries(base: Path) -> dict[str, Path]:
    return {name: base / 'bin' / f'{name}.exe' for name in ('mysqld', 'mysql', 'mysqladmin')}


def client_args(port: int) -> list[str]:
    return ['--no-defaults', '--protocol=tcp', '--host=127.0.0.1', f'--port={port}',
            '--user=root', '--skip-password', '--default-character-set=utf8mb4',
            '--batch', '--skip-column-names']


def run(binaries_map: dict[str, Path], args: list[str], sql: str = '',
        timeout: int = 120) -> subprocess.CompletedProcess[str]:
    return subprocess.run([str(binaries_map['mysql']), *args], input=sql, encoding='utf-8',
                          capture_output=True, timeout=timeout,
                          creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0), check=False)


def port_open(port: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.settimeout(0.6)
        return sock.connect_ex(('127.0.0.1', port)) == 0


def read_state() -> dict:
    if STATE_FILE.is_file():
        try:
            return json.loads(STATE_FILE.read_text(encoding='utf-8'))
        except (OSError, ValueError):
            return {}
    return {}


def write_state(state: dict) -> None:
    STATE_FILE.parent.mkdir(parents=True, exist_ok=True)
    STATE_FILE.write_text(json.dumps(state, ensure_ascii=False, indent=2), encoding='utf-8')


def ping(binaries_map: dict[str, Path], port: int) -> bool:
    result = subprocess.run(
        [str(binaries_map['mysqladmin']), *client_args(port)[:6], '--connect-timeout=2', 'ping'],
        capture_output=True, timeout=8,
        creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0), check=False)
    return result.returncode == 0


def wait_ready(binaries_map: dict[str, Path], port: int, seconds: float = 90.0) -> bool:
    deadline = time.time() + seconds
    while time.time() < deadline:
        if ping(binaries_map, port):
            return True
        time.sleep(0.7)
    return False


def ensure_ascii_path(data_dir: Path) -> None:
    try:
        str(data_dir).encode('ascii')
    except UnicodeEncodeError:
        raise SystemExit(
            '数据目录包含非 ASCII 字符，本机 mysqld 无法在该路径启动：' + str(data_dir) + '\n'
            r'请用 --data-dir 指定纯英文路径（默认已使用 %LOCALAPPDATA%\campus-space\mysql-data）。')


def initialize(binaries_map: dict[str, Path], base: Path, data_dir: Path) -> None:
    ensure_ascii_path(data_dir)
    data_dir.mkdir(parents=True, exist_ok=True)
    result = subprocess.run(
        [str(binaries_map['mysqld']), '--no-defaults', '--initialize-insecure',
         f'--basedir={base}', f'--datadir={data_dir}',
         '--innodb-redo-log-capacity=16777216', '--skip-log-bin'],
        capture_output=True, timeout=300,
        creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0), check=False)
    if result.returncode:
        raise SystemExit('初始化失败：' + result.stderr.decode('utf-8', 'replace')[:500])


def start_server(binaries_map: dict[str, Path], base: Path, data_dir: Path, port: int,
                 log_file: Path) -> subprocess.Popen[bytes]:
    log_file.parent.mkdir(parents=True, exist_ok=True)
    log_handle = open(log_file, 'ab')
    flags = 0
    for flag_name in ('CREATE_NO_WINDOW', 'DETACHED_PROCESS'):
        flags |= getattr(subprocess, flag_name, 0)
    process = subprocess.Popen(
        [str(binaries_map['mysqld']), '--no-defaults', f'--basedir={base}', f'--datadir={data_dir}',
         f'--port={port}', '--bind-address=127.0.0.1', '--skip-log-bin',
         '--mysqlx=0', '--innodb-buffer-pool-size=134217728',
         '--innodb-redo-log-capacity=16777216', f'--log-error={log_file}'],
        stdin=subprocess.DEVNULL, stdout=log_handle, stderr=log_handle,
        creationflags=flags, close_fds=True)
    process.poll()
    return process


def existing_tables(binaries_map: dict[str, Path], port: int) -> int:
    result = run(binaries_map, client_args(port),
                 'SELECT COUNT(*) FROM information_schema.tables '
                 f"WHERE table_schema='{DB_NAME}';")
    return int(result.stdout.strip() or 0)


def apply_schema(binaries_map: dict[str, Path], port: int) -> dict:
    args = client_args(port)
    statements = [f'CREATE DATABASE IF NOT EXISTS {DB_NAME} '
                  'CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;']
    result = run(binaries_map, args, ';'.join(statements))
    if result.returncode:
        raise SystemExit('创建数据库失败：' + result.stderr[:400])
    order = ['V1__stage3_schema.sql', 'V2__stage4_supplement.sql', 'V3__demo_data.sql']
    applied = []
    for filename in order:
        path = SCHEMA_DIR / filename
        if not path.is_file():
            raise SystemExit(f'缺少建表脚本：{path}')
        result = run(binaries_map, args + [DB_NAME], path.read_text(encoding='utf-8'),
                     timeout=180)
        if result.returncode:
            raise SystemExit(f'{filename} 执行失败：' + result.stderr[:600])
        applied.append(filename)
    version = run(binaries_map, args, 'SELECT VERSION();')
    return {
        'applied': applied,
        'table_count': existing_tables(binaries_map, port),
        'server_version': version.stdout.strip(),
    }


def recreate_database(binaries_map: dict[str, Path], port: int) -> None:
    """删除并重建 campus_space（仅本地隔离实例使用，不影响 3306 上的既有数据库）。"""
    result = run(binaries_map, client_args(port), f'DROP DATABASE IF EXISTS {DB_NAME};')
    if result.returncode:
        raise SystemExit('删除测试库失败：' + result.stderr[:400])


def command_start(args: argparse.Namespace) -> int:
    base = Path(args.mysql_base) if args.mysql_base else mysql_base()
    binaries_map = binaries(base)
    data_dir = Path(args.data_dir) if args.data_dir else DEFAULT_DATA_DIR
    ensure_ascii_path(data_dir)
    port = args.port
    if ping(binaries_map, port):
        print(f'实例已在运行（127.0.0.1:{port}），不重复启动。')
    else:
        if not (data_dir / 'mysql').is_dir():
            print(f'首次初始化数据目录：{data_dir}')
            initialize(binaries_map, base, data_dir)
        print(f'启动 mysqld：127.0.0.1:{port}（日志 {DEFAULT_LOG}）')
        process = start_server(binaries_map, base, data_dir, port, DEFAULT_LOG)
        if not wait_ready(binaries_map, port):
            raise SystemExit('mysqld 未能就绪，请查看日志：' + str(DEFAULT_LOG))
        write_state({'port': port, 'data_dir': str(data_dir), 'pid': process.pid,
                     'base': str(base)})
    existing = existing_tables(binaries_map, port)
    if existing > 0:
        version = run(binaries_map, client_args(port), 'SELECT VERSION();')
        info = {'applied': [], 'table_count': existing, 'server_version': version.stdout.strip()}
        print(f'检测到已有 {existing} 张表，跳过建表（如需重放请执行 apply）。')
    else:
        info = apply_schema(binaries_map, port)
    state = read_state()
    state.update({'port': port, 'data_dir': str(data_dir), 'base': str(base),
                  'database': DB_NAME, 'table_count': info['table_count'],
                  'server_version': info['server_version'],
                  'applied': info['applied'], 'updated_at': time.strftime('%Y-%m-%d %H:%M:%S')})
    write_state(state)
    print(f"数据库 {DB_NAME} 就绪：MySQL {info['server_version']}，"
          f"表数量 {info['table_count']}，脚本顺序 {' -> '.join(info['applied'])}")
    print(f'JDBC 示例：jdbc:mysql://127.0.0.1:{port}/{DB_NAME}?serverTimezone=Asia/Shanghai'
          '&connectionTimeZone=Asia/Shanghai&useSSL=false')
    return 0


def command_status(args: argparse.Namespace) -> int:
    state = read_state()
    port = args.port or state.get('port', DEFAULT_PORT)
    base = Path(args.mysql_base) if args.mysql_base else mysql_base()
    binaries_map = binaries(base)
    alive = ping(binaries_map, port)
    print(f'实例状态：{"运行中" if alive else "未运行"}（127.0.0.1:{port}）')
    print(f"数据目录：{state.get('data_dir', DEFAULT_DATA_DIR)}")
    if alive:
        info = run(binaries_map, client_args(port),
                   "SELECT COUNT(*) FROM information_schema.tables "
                   f"WHERE table_schema='{DB_NAME}';")
        version = run(binaries_map, client_args(port), 'SELECT VERSION();')
        print(f"MySQL 版本：{version.stdout.strip()}；{DB_NAME} 表数量：{info.stdout.strip()}")
    return 0 if alive else 1


def command_apply(args: argparse.Namespace) -> int:
    base = Path(args.mysql_base) if args.mysql_base else mysql_base()
    binaries_map = binaries(base)
    state = read_state()
    port = args.port or state.get('port', DEFAULT_PORT)
    if not ping(binaries_map, port):
        raise SystemExit('实例未运行，请先执行 start')
    print(f'注意：将删除并重建本地测试库 {DB_NAME}（仅隔离实例，不影响 3306 既有库）。')
    recreate_database(binaries_map, port)
    info = apply_schema(binaries_map, port)
    print(f"已重放建表脚本：{' -> '.join(info['applied'])}；表数量 {info['table_count']}")
    return 0


def command_stop(args: argparse.Namespace) -> int:
    base = Path(args.mysql_base) if args.mysql_base else mysql_base()
    binaries_map = binaries(base)
    state = read_state()
    port = args.port or state.get('port', DEFAULT_PORT)
    if not ping(binaries_map, port):
        print('实例未运行。')
        return 0
    subprocess.run([str(binaries_map['mysqladmin']), *client_args(port)[:6], 'shutdown'],
                   capture_output=True, timeout=60,
                   creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0), check=False)
    for _ in range(30):
        if not port_open(port):
            print('实例已停止。')
            return 0
        time.sleep(0.5)
    print('停止超时，请检查进程。')
    return 1


def command_reset(args: argparse.Namespace) -> int:
    command_stop(args)
    data_dir = Path(args.data_dir) if args.data_dir else DEFAULT_DATA_DIR
    if data_dir.is_dir():
        print(f'删除数据目录：{data_dir}')
        import shutil
        shutil.rmtree(data_dir, ignore_errors=True)
    if STATE_FILE.is_file():
        STATE_FILE.unlink()
    print('已重置，下一步执行 start。')
    return 0


def main(argv: list[str] | None = None) -> int:
    reconfigure_stdio()
    parser = argparse.ArgumentParser(description='本地隔离 MySQL 开发库管理')
    parser.add_argument('command', choices=['start', 'status', 'apply', 'stop', 'reset'])
    parser.add_argument('--port', type=int, default=None)
    parser.add_argument('--data-dir', default=None)
    parser.add_argument('--mysql-base', default=None)
    args = parser.parse_args(argv)
    if args.port is None:
        args.port = DEFAULT_PORT
    handler = {
        'start': command_start,
        'status': command_status,
        'apply': command_apply,
        'stop': command_stop,
        'reset': command_reset,
    }[args.command]
    return handler(args)


if __name__ == '__main__':
    raise SystemExit(main())
