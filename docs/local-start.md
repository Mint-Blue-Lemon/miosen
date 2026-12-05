# 本地启动

只想在空库验证登录时，优先使用 [Docker 单体快速开始](docker-quickstart.md)。以下为源码调试和原生部署：Java 和前端在宿主机运行，可选用基础设施 Compose 提供独立的 MySQL、Redis。

所有命令从仓库根目录执行，除非标注了工作目录。后端需要 JDK 21 和 Maven 3.9.x；先用 `mvn -v` 确认 Maven 实际使用 JDK 21。前端推荐 Node.js 24.x，最低小版本见[配套前端安装说明](https://github.com/Mint-Blue-Lemon/miosen-vue#快速启动)。使用独立本地 MySQL/Redis，与其他系统共用实例时至少为基础版分配独立数据库、用户和 Redis 逻辑库。部分接口策略和锁使用共享键名，不能同用一个 Redis 逻辑库。真实租户数据不可在关闭租户隔离的实例中运行。

## 1. 配置数据库和 Redis

用 MySQL 管理员执行以下 SQL，将密码占位符换成自己生成的密码；不要把执行结果或数据库备份提交到仓库：

```sql
CREATE DATABASE miosen_core CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'miosen_core'@'localhost' IDENTIFIED BY '<独立随机密码>';
GRANT ALL ON miosen_core.* TO 'miosen_core'@'localhost';
```

确保该账号可以通过 MySQL 本地 TCP 连接，并能在该空库中建表、建索引和创建临时表。默认 JDBC 地址为 `jdbc:mysql://127.0.0.1:3306/miosen_core?serverTimezone=UTC&characterEncoding=utf8`，Redis 为 `127.0.0.1:6379`。

| 变量 | 用途 |
| --- | --- |
| `CORE_DB_URL`、`CORE_DB_USER`、`CORE_DB_PASSWORD` | 独立 MySQL 连接；密码必须设置，禁止同用原产品账号 |
| `CORE_REDIS_HOST`、`CORE_REDIS_PORT`、`CORE_REDIS_PASSWORD`、`CORE_REDIS_DATABASE` | 同一套 Core 服务共用，其他环境和原产品不得共用这个 Redis 逻辑库 |
| `CORE_JWT_SECRET` | 所有后端服务使用同一个随机密钥；至少 32 字节，Base64 编码；不要与原产品共用 |
| `CORE_ADMIN_PASSWORD` | 单体或 system 首次启动需要，12 至 72 个 UTF-8 字节且无首尾空格 |
| `CORE_TENANCY_ENABLED` | 默认 `false`；空库启用时为 `true`，所有服务保持一致 |
| `CORE_REGISTRATION_ENABLED` | 默认为 `false`；设为 `true` 可开放本地注册 |
| `CORE_TENANT_SELF_SERVICE_ENABLED` | 租户模式默认不开放自助建企业；如需开放，与注册开关同时设为 `true` |
| `CORE_UPLOAD_DIR`、`CORE_UPLOAD_CHUNK_DIR` | 文件和上传分片，默认 `./data/uploads` 与 `./data/chunks`；部署时给单体或 auth 配置可写的持久化目录 |
| `CORE_BIND_ADDRESS`、`CORE_STANDALONE_PORT` | 单体默认监听 `127.0.0.1:18091`；同机反代时保留回环地址 |

在启动进程的环境中提供变量，不需要 `.env`。也可以填写[外部 YAML 示例](../deploy/config/local-runtime.example.yml)并用 `spring.config.additional-location` 指向项目外文件。各配置方式的适用范围、实际默认值和覆盖关系见[配置索引](configuration.md)。需要数据库、Redis 容器，或希望应用统一从 Nacos 获取配置，请使用 [Nacos 与基础配置](nacos.md) 中随仓的模板及操作步骤。

在 Bash 中设置变量：

```bash
export CORE_DB_USER=miosen_core
read -rsp 'MySQL password: ' CORE_DB_PASSWORD; echo; export CORE_DB_PASSWORD
read -rsp 'Initial admin password: ' CORE_ADMIN_PASSWORD; echo; export CORE_ADMIN_PASSWORD
export CORE_REDIS_DATABASE=1 # Use an unused logical database.
export CORE_JWT_SECRET="$(openssl rand -base64 32)"
```

或在 PowerShell 中：

```powershell
$env:CORE_DB_USER = 'miosen_core'
$env:CORE_DB_PASSWORD = Read-Host 'MySQL password' -MaskInput
$env:CORE_ADMIN_PASSWORD = Read-Host 'Initial admin password' -MaskInput
$env:CORE_REDIS_DATABASE = '1' # Use an unused logical database.
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
$env:CORE_JWT_SECRET = [Convert]::ToBase64String($bytes)
```

使用 PowerShell 7.2+ 执行上述 `Read-Host -MaskInput`。Redis 有密码则提供 `CORE_REDIS_PASSWORD`。示例的随机 JWT 密钥仅在首次配置时生成；同一套部署的进程共用它，重启时保留，变更会让已有令牌失效。生产环境由服务管理器注入变量，不把凭据写入源码或前端包。

## 2. 后端

在两种启动方式中选一种。两者都由 Liquibase 初始化框架表和授权种子，首次安装以 `CORE_ADMIN_PASSWORD` 建立 `admin`。不要用已存在其他应用表的库；成功初始化后可移除首次安装密码。

如果 Windows 上使用的 JDK 在 **测试或启动** 时报告 `Unable to establish loopback connection`，且堆栈包含 `UnixDomainSockets.connect0`，可在当前 PowerShell 临时执行 `$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=C:/core-loopback-unused'`（选一个不存在的短路径），让 JDK 回退到 TCP 回环。已有 JVM 参数时保留原值并追加，不改系统级配置。

### 单体（推荐）

```sh
mvn -pl standalone -am verify
java -jar standalone/target/standalone-1.0-SNAPSHOT.jar
```

只需运行上述一个 JAR。`auth`、`system` 和 `Messaging` 由同一个 Spring Boot 应用加载，原服务间调用改用进程内 Bean。等待 `http://127.0.0.1:18091/actuator/health/readiness` 返回 `UP`，再用 `http://127.0.0.1:18091/management/user/login` 验证登录配置。`/common`、`/management`、`/messaging` 仍用于区分业务路由。

### 微服务

```sh
mvn verify
```

分别在四个终端按表中顺序启动。各终端环境变量不会自动共享：每个进程需要相同的数据库、Redis、JWT 和租户配置，或者显式加载同一份[外部 YAML](configuration.md#原生进程)。`CORE_ADMIN_PASSWORD` 仅交给负责初始化的 system。第一次安装必须等 system 的就绪检查返回 `UP`，再启动 auth 和 Messaging；两者就绪后再启动 Gateway。端口可连接或日志显示 `Started` 不代表迁移、初始管理员和接口策略已准备完毕。

| 服务 | 命令 | 本地就绪检查 |
| --- | --- | --- |
| system | `java -jar system/target/system-1.0-SNAPSHOT-exec.jar` | `http://127.0.0.1:18093/management/actuator/health/readiness` |
| auth | `java -jar auth/target/auth-1.0-SNAPSHOT-exec.jar` | `http://127.0.0.1:18092/common/actuator/health/readiness` |
| Messaging | `java -jar Messaging/target/Messaging-1.0-SNAPSHOT-exec.jar` | `http://127.0.0.1:18094/messaging/actuator/health/readiness` |
| Gateway | `java -jar Gateway/target/Gateway-1.0-SNAPSHOT.jar` | `http://127.0.0.1:18091/actuator/health/readiness` |

微服务的 `*-exec.jar` 可执行，未加分类后缀的是单体模块使用的普通 JAR。默认服务发现使用静态地址。修改端口时，调用方的对应 URI 也要指向新地址：

| 服务 | 监听变量 | 发现地址变量 |
| --- | --- | --- |
| system | `CORE_SYSTEM_PORT` | `CORE_SYSTEM_URI` |
| auth | `CORE_AUTH_PORT` | `CORE_AUTH_URI` |
| Messaging | `CORE_MESSAGING_PORT` | `CORE_MESSAGING_URI` |
| Gateway | `CORE_GATEWAY_PORT` | `CORE_GATEWAY_URI` |

不要把业务服务端口作为公网入口。两种模式的前端开发代理默认都指向 `127.0.0.1:18091`，更改入口地址时设置 `VITE_API_PROXY_URL`。

## 3. 前端与验收

以下假定配套的 `miosen-vue` 与后端仓库在同一父目录。

```sh
cd ../miosen-vue
npm ci
npm run dev
```

登录地址为 `http://127.0.0.1:5186/login`。浏览器验收使用独立测试数据库、Redis 和上传目录，会写入测试账号、企业和文件，不要对生产库运行。启动测试后端前设置 `CORE_REGISTRATION_ENABLED=true`；多租户验收在另一空库中同时设置 `CORE_TENANCY_ENABLED=true` 和 `CORE_TENANT_SELF_SERVICE_ENABLED=true`。

在前端测试终端设置 `CORE_E2E_URL=http://127.0.0.1:5186`、`CORE_ADMIN_PASSWORD` 为该测试库管理员的当前密码，以及 `CORE_E2E_EXPECT_TENANCY=true` 或 `false`。缺少配置或注册、租户模式与预期不匹配会使验收失败；验收默认关闭注册的安装时，另设 `CORE_E2E_EXPECT_REGISTRATION=false`。按[前端验收指南](https://github.com/Mint-Blue-Lemon/miosen-vue/blob/main/docs/deploy-and-test.md#端到端检查)启动站点并执行：

```sh
npx playwright install chromium
npm run test:e2e
```

生产构建用 `npm run build`，部署和同源反代见[部署文档](deploy.md)。不要发布 Vite 开发服务器。第三方登录启用前要设置 `CORE_FRONTEND_URL` 和供应商回调；发送邮件、短信、OSS 直传需要安装者自行配置外部账号。
