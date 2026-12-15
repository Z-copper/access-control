#!/usr/bin/env python3
"""开发/演示用：为门锁设备生成或设置设备凭证（只把 SHA-256 摘要写入数据库，明文仅打印一次）。

用法：
  python tools/device_credential.py --device DEMO-LOCK-101 --generate
  python tools/device_credential.py --device-id 2 --set SomeCredential
  python tools/device_credential.py --device DEMO-LOCK-101 --generate --db campus_space
数据库默认 127.0.0.1:3307 root 无密码（与 tools/dev_db.py 一致）。
明文同时追加到 项目代码/.local/device-credentials.txt（已被 .gitignore 忽略）。
"""
from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import secrets
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MYSQL = r'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'


def mysql(sql: str, database: str, port: int) -> tuple[int, str]:
    args = [MYSQL, '--no-defaults', '--protocol=tcp', '--host=127.0.0.1', f'--port={port}',
            '--user=root', '--skip-password', '--default-character-set=utf8mb4',
            '--batch', '--skip-column-names', database]
    result = subprocess.run(args, input=sql, capture_output=True, text=True, encoding='utf-8',
                            errors='replace', timeout=60,
                            creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0), check=False)
    return result.returncode, (result.stdout or result.stderr).strip()


def main() -> int:
    parser = argparse.ArgumentParser(description='设置门锁设备凭证（只保存 SHA-256 摘要）')
    parser.add_argument('--device', help='设备编号 device_code')
    parser.add_argument('--device-id', type=int, help='门锁主键 id')
    parser.add_argument('--set', dest='credential', help='指定明文凭证（不指定则随机生成）')
    parser.add_argument('--generate', action='store_true', help='随机生成凭证（默认）')
    parser.add_argument('--db', default='campus_space')
    parser.add_argument('--port', type=int, default=3307)
    args = parser.parse_args()
    if not args.device and not args.device_id:
        parser.error('需要 --device 或 --device-id')
    credential = args.credential or secrets.token_urlsafe(24)
    digest_hex = hashlib.sha256(credential.encode('utf-8')).hexdigest()
    where = f"id = {args.device_id}" if args.device_id else "device_code = '" + args.device.replace("'", "''") + "'"
    sql = (f"UPDATE door_lock SET credential_hash = UNHEX('{digest_hex}'), "
           f"credential_version = COALESCE(credential_version, 0) + 1 WHERE {where};")
    code, out = mysql(sql, args.db, args.port)
    if code:
        print('设置凭证失败: ' + out, file=sys.stderr)
        return 1
    code, row = mysql(f"SELECT id, device_code, room_id FROM door_lock WHERE {where};", args.db, args.port)
    if code or not row:
        print('未找到对应门锁: ' + row, file=sys.stderr)
        return 1
    device_id, device_code, room_id = row.split('\t')
    print(f'设备: id={device_id} code={device_code} roomId={room_id if room_id != "NULL" else "(未绑定)"}')
    print(f'设备凭证（仅本次显示，请立即保存）: {credential}')
    local = ROOT / '.local'
    local.mkdir(exist_ok=True)
    with open(local / 'device-credentials.txt', 'a', encoding='utf-8') as handle:
        handle.write(f'{dt.datetime.now():%Y-%m-%d %H:%M:%S}\t{device_code}\t{credential}\n')
    print('已追加到 ' + str(local / 'device-credentials.txt'))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
