# 校园空间预约与门禁管理系统 · 项目代码

毕业设计工程：基于 Spring Boot 的校园空间预约与门禁管理系统。
本目录只放代码，阶段文档在上级目录 `E:\毕设\第N阶段成果\`。

## 目录

| 目录 | 说明 |
| --- | --- |
| `backend/` | Spring Boot 3.4.8 后端（Java 17），唯一服务 |
| `web/` | Vue 3 + Vite + TypeScript 前端（学生端与管理端） |
| `miniapp/` | uni-app 微信小程序骨架（HBuilderX 导入） |
| `tools/dev_db.py` | 本地隔离 MySQL 开发库管理（默认 127.0.0.1:3307） |
| `第五阶段成果`（上级目录） | 启动说明、连接测试记录、连接自检脚本与结果 |

## 快速开始

```powershell
# 1) 测试数据库（首次自动初始化并建表，28 张表）
python tools/dev_db.py start

# 2) 后端
$env:JAVA_HOME = "E:\jdk17"
$env:Path = "E:\jdk17\bin;D:\apache-maven-3.9.6-bin\apache-maven-3.9.6\bin;" + $env:Path
cd backend; mvn -B package; java -jar target\campus-space-backend.jar

# 3) 前端（另开终端）
cd web; npm run dev      # http://127.0.0.1:5173

# 4) 连接自检（脚本在上级目录的第五阶段成果中）
python ..\第五阶段成果\03_连接自检.py
```

## 当前进度

- 第一至第四阶段：需求、流程、数据库、接口与结构设计已完成（见 `..\第N阶段成果\`）。
- 第五阶段：基础工程搭建完成，连接自检 29/29 通过；业务接口未实现。
- 敏感配置均通过环境变量注入：`JWT_SECRET`、`PASSWORD_DERIVE_SECRET`、`DEEPSEEK_API_KEY`、
  `WECHAT_APP_ID`、`WECHAT_APP_SECRET`；仓库与文档不保存任何取值。

## 环境注意

- 本机 E 盘空间紧张：`backend/target` 与 `web/node_modules` 是指向 C 盘缓存目录的目录联接，
  因此**不要使用 `mvn clean`**（会因删除联接失败），用 `mvn -B package`。
- 重新安装前端依赖需在 C 盘暂存目录安装后再建联接，见第五阶段连接测试记录第四节。
- 开发库数据目录在 `%LOCALAPPDATA%\campus-space\mysql-data`（mysqld 不支持含中文的数据目录）。

## 版本控制与双仓库

- 主分支：main；开发子阶段分支：stage-01-auth、stage-02-resources、stage-03-reservations、stage-04-access、stage-05-groups、stage-06-miniapp、stage-07-ai
- 远程：origin = Gitee（https://gitee.com/Z_Cu/cu.git），github = GitHub（https://github.com/Z-copper/access-control.git）

`powershell
# 推送当前分支到两个仓库（先推 Gitee 再推 GitHub，并核对两端提交一致）
git push origin HEAD
git push github HEAD
git ls-remote --heads origin
git ls-remote --heads github
`

- 每个子阶段：从同步后的 main 创建阶段分支 → 模块完成后自检、提交、两端推送 → 阶段结束后合并 main 并逐端核对。
- 本仓库不提交任何密钥、令牌、.env.local、pplication-local.yml 与构建产物（见 .gitignore）。