# scweb

Vite + React 19 + TypeScript 的深色团队协作界面。使用 TanStack Query、React Router、Lucide。

在仓库根目录先运行 `./scripts/start-infra.ps1` 和 `./scripts/start-backend.ps1`，再运行 `./scripts/start-web.ps1`。

也可在本目录运行：

```powershell
npm ci
npm run dev
```

打开 `http://127.0.0.1:5173`。`/api` 通过 Vite 代理到 `127.0.0.1:8080`。生产部署将 `dist` 作为静态文件并把 `/api` 代理到后端同一站点；不要将 Cookie 登录改成客户端存储密码或 Token。

```powershell
npm run lint
npm run build
```

`src/features` 按空间、项目、成员、任务组织。`src/shared` 提供类型、安全请求、UI、日期、会话与动作 Hook。使用严格 TypeScript，表单、轮询和缓存错误均展示给用户。服务端状态以 API 为准；localStorage 仅保存空间偏好。

当前支持真实基础协作和人工跨项目协作。左侧“跨项目协作”处理邀请并进入共同会话；协调任务支持版本方案、共同确认与交付验收，开发任务右侧显示正式方案和采用/交付入口。不包含 Agent、沙箱、Git 同步、邮件发送或 PR 自动化。
