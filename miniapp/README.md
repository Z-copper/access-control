# 小程序端（uni-app + Vue3，微信小程序学生端）

学生端小程序，复用后端 `/api` 接口。当前为第五阶段骨架：首页可测试后端连通，登录/绑定与预约页面在第六阶段实现。

## AppID

`manifest.json` 已配置：`wx223d9b7aa541ac5a`（`src/manifest.json` 的 `appid` 与 `mp-weixin.appid`）。

## 构建（无需 HBuilderX）

```powershell
cd E:\毕设\项目代码\miniapp
npm run build:mp-weixin     # 输出 dist\build\mp-weixin
npm run dev:mp-weixin       # 开发模式，监听改动输出 dist\dev\mp-weixin
```

依赖已安装（`node_modules` 是指向 C 盘缓存的目录联接，E 盘空间不足以直接安装）。

## 在微信开发者工具中运行

方式一（手动）：打开微信开发者工具 → 导入项目 → 目录选 `dist\build\mp-weixin`（AppID 已在该目录的 `project.config.json` 中），开发者工具会勾选“不校验合法域名”（`urlCheck: false`）。

方式二（命令行）：先在 设置 → 安全设置 中开启“服务端口”，然后：

```powershell
& "D:\微信web开发者工具\cli.bat" open --project "E:\毕设\项目代码\miniapp\dist\build\mp-weixin"
```

> 本机已验证（2026-12-15）：用上述 CLI 打开成功，模拟器首页自动调用 `GET /api/health`，显示
> 服务状态 UP、服务器时间、版本 0.5.0。截图见 `E:\毕设\第五阶段成果\小程序模拟器连通截图.png`。
> 若 CLI 从脚本/CI 环境调用，注意清除 `ELECTRON_RUN_AS_NODE` 环境变量，否则工具会以纯 Node 模式启动后立即退出。

## 已知限制

- 需要登录微信开发者工具，并用有该 AppID 权限的微信号；未验证登录态。
- 小程序内 `common/config.js` 的后端地址是 `http://127.0.0.1:8080/api`，仅适用于开发者工具调试；
  真机/体验版需要 HTTPS 且域名已备案并在公众平台配置 request 合法域名。
- `WECHAT_APP_SECRET` 未提供，`/api/auth/wx-login` 无法真正换取 openid（第六阶段接入时配置）。