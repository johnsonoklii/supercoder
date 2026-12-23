# scplatform

Java 21 + Spring Boot 4.2.0 + MyBatis-Plus 3.5.19 的协作平台后端。使用 Spring Boot 4 专用 Starter，默认连接 WSL Docker PostgreSQL 16，Flyway 自动执行迁移。

从仓库根目录运行：

```powershell
./scripts/start-infra.ps1
./scripts/start-backend.ps1
```

接口根地址：`http://127.0.0.1:8080/api`，健康检查：`GET /api/health`。

在本目录运行测试：

```powershell
./mvnw.cmd test
./mvnw.cmd package
```

普通测试使用内存 H2，不依赖 Docker；生产包不包含 H2。真实 PostgreSQL 集成测试指定独立测试数据库的 `TEST_DATABASE_URL`、`TEST_DATABASE_USERNAME`、`TEST_DATABASE_PASSWORD` 后，执行 `./mvnw.cmd -Dtest=FoundationHttpTests test`。不要将测试配置指向开发或生产数据库。

模块：`identity` 账号、`collaboration` 团队/项目/邀请、`task` 任务/讨论、`coordination` 人工跨项目协作。每个模块按 `interfaces → application → domain` 组织，`infrastructure` 实现领域仓储接口。

跨项目协作支持双方显式接受、独立任务授权、主群共同方案、版本确认/发布/采用、人工交付/退回及整体验收。Flyway V6–V8 已包含相应结构，协调任务免分支，旧同项目父子组规则保留。主任务状态修改与重新打开要求负责人或项目管理员及期望版本；通知按当前权限返回方案/交付/子任务目的地。Agent、沙箱及 PR/合并仍为后续阶段。

持久层使用独立 DO、BaseMapper、Lambda Wrapper 和 Mapper XML；领域模型不包含持久层注解。已配置乐观锁与分页插件，消息分页继续使用 ID 游标。复合成员主键和行锁由 XML 显式处理。迁移无需修改现有表或转换数据。

`MybatisPersistenceTests` 验证乐观锁冲突、空值清除、消息分页/隔离和复合成员操作。设置上述 `TEST_DATABASE_*` 环境变量后运行 `./mvnw.cmd verify`，会将 HTTP 与持久层集成测试连接到独立 PostgreSQL 测试库；领域测试和上下文启动测试保持独立。

数据库密码从仓库 `infra/.env` 或环境变量读取，启动时工作目录需为 `apps/scplatform`。可通过 `DATABASE_URL`、`DATABASE_USERNAME`、`DATABASE_PASSWORD` 覆盖连接，`PORT` 覆盖监听端口。HTTPS 部署设置 `COOKIE_SECURE=true`，前端与 `/api` 通过同一站点代理。

Maven Wrapper 固定为 3.9.11。IDE 的 Maven home 应指向 Maven 安装目录，settings 文件可单独指定，避免把 `conf` 当作 Maven home。
