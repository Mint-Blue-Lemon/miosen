# Nacos 与基础配置

仓库提供可以版本追踪的配置模板、启动接入和导入工具。实际环境的密码、签名密钥、域名与数据库地址由安装者填写，不分发现网配置。**无需 `.env` 文件**：可以使用终端环境变量，也可以使用项目外受限权限的 YAML 文件。

## 选择运行方式

| 方式 | Nacos 的职责 | 应用入口 |
| --- | --- | --- |
| 默认单体 | 不连接 Nacos | 单个 `standalone` JAR |
| 单体 + `nacos` profile | 只读取配置，不注册或发现微服务 | 同一个单体 JAR |
| 默认微服务 | 不连接 Nacos，使用 `CORE_*_URI` 静态地址 | system、auth、Messaging、Gateway |
| 微服务 + `nacos` profile | 配置中心与服务注册发现 | 同样四个 JAR，统一激活 `nacos` |

启用 Nacos 后，静态实例配置不会加载；不能依赖旧的 `CORE_AUTH_URI` 等变量兜底。调用权限和网关信任签名保持原规则，Nacos 不负责用户授权。安装者需要可用的 Nacos 3，本文固定使用 **3.1.1** 作为接入验证版本，不表示它是最新版本。

## 随仓文件

| 路径 | 用途 |
| --- | --- |
| [`deploy/nacos/templates/`](../deploy/nacos/templates/) | 六个不含实际凭据的 Data ID 模板 |
| [`scripts/nacos_config.py`](../scripts/nacos_config.py) | Python 3.10+ 标准库工具：渲染、只读检查、导入和备份 |
| [`core-nacos.yml`](../framework/src/main/resources/core-nacos.yml) | 正确的配置中心及注册中心前缀、导入顺序与监控地址 |
| [`nacos-bootstrap.example.yml`](../deploy/config/nacos-bootstrap.example.yml) | 不依赖终端变量的 Nacos 连接配置示例 |
| [`local-runtime.example.yml`](../deploy/config/local-runtime.example.yml) | 不使用 Nacos 时的外部配置示例 |
| [`deploy/docker/compose.yml`](../deploy/docker/compose.yml) | 可选的本地 MySQL、Redis，使用独立持久卷 |
| [`deploy/docker/nacos.yml`](../deploy/docker/nacos.yml) | 可选的本地 Nacos 3，鉴权开启、内置数据库持久化 |

Nacos 服务器自身的配置库与应用业务库不同。本地示例用持久卷保存 Nacos 内置数据库，不需要把 Nacos 的表导入 `miosen_core`。生产集群、外部配置库备份与高可用需按 Nacos 官方部署方案单独配置。应用变量的完整说明见[配置索引](configuration.md)。

## 1. 准备基础设施

已有独立 MySQL、Redis、Nacos 时可跳过容器启动。首次安装需要独立业务空库，参见[本地启动](local-start.md)。使用容器时，需 Docker Compose v2；在仓库根目录设置 `CORE_DB_PASSWORD` 和 `CORE_REDIS_PASSWORD`，运行：

```sh
docker compose -f deploy/docker/compose.yml up -d --wait
```

MySQL 默认 `127.0.0.1:3306/miosen_core`、账号 `miosen_core`；Redis 默认 `127.0.0.1:6379`。端口被占用时通过 `CORE_MYSQL_PORT`、`CORE_REDIS_PORT` 修改，随后把 `CORE_DB_URL` 中的端口改为实际端口；`CORE_REDIS_PORT` 由容器和应用共用。Docker 示例的 `MYSQL_*` 只在首次创建数据卷时初始化，修改变量不会重置已有数据库用户密码。停止服务使用 `docker compose -f deploy/docker/compose.yml stop`，不要在需要保留数据时执行 `down -v`。

如果当前目录遗留了旧 `.env`，运行 Compose 前设置 `COMPOSE_DISABLE_ENV_FILE=1`，避免读取旧变量。生产远程数据库应按[部署文档](deploy.md)验证 TLS 证书和主机名。应用直接使用上述容器默认的 MySQL TLS 能力，无需为本地启动关闭 TLS 或开启公钥自动获取。

Nacos 示例需要另外生成服务器签名密钥和身份密钥；它们不同于应用 JWT 密钥。PowerShell 7.2+：

```powershell
$env:CORE_NACOS_AUTH_TOKEN = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:CORE_NACOS_IDENTITY_VALUE = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
docker compose -f deploy/docker/nacos.yml up -d
```

Bash：

```bash
export CORE_NACOS_AUTH_TOKEN="$(openssl rand -base64 32)"
export CORE_NACOS_IDENTITY_VALUE="$(openssl rand -hex 32)"
docker compose -f deploy/docker/nacos.yml up -d
```

生成一次后妥善保存，重建容器沿用相同值。打开 `http://127.0.0.1:8080/`，在首次安装页面为 Nacos 管理员设密。**8080 是控制台；8848 是客户端入口，客户端还需可达 9848 gRPC 端口**。不要把控制台页面地址填写到 `CORE_NACOS_SERVER_ADDR`。此示例仅发布到回环地址，适用于应用运行在宿主机上。

正式环境为导入工具提供受控的配置管理账号，为应用提供具备所需配置读取、服务注册及监控查询权限的专用账号，不让浏览器获得 Nacos 凭据。控制台和 gRPC 只向运维及服务内网开放。

## 2. 生成环境配置

在当前终端设置[本地启动](local-start.md#1-配置数据库和-redis)列出的数据库、Redis、JWT 和租户变量。工具要求 `CORE_DB_PASSWORD`、`CORE_JWT_SECRET`；其他值可使用模板默认值。JWT 密钥至少 32 字节并编码为 Base64，沿用已有环境的密钥，不要每次导入重新生成。

渲染前还应设置实际 `CORE_FRONTEND_URL`、`CORE_ALLOWED_ORIGINS` 和文件目录；生产使用 HTTPS 站点与持久化绝对目录。生成配置默认使用 Redis 逻辑库 `1`，复用 Redis 前确认该逻辑库未被其他环境占用。首次安装管理员密码不上传 Nacos，只临时交给单体或 system 进程。

```sh
python scripts/nacos_config.py render
```

生成结果在 `secrets/nacos/`，已被 Git 忽略。文件中的字符串按 YAML 安全转义，不会因密码包含引号、冒号或反斜线破坏结构。可在受控编辑器中修改生成的 YAML。工具拒绝覆盖已有生成文件；需要重新渲染时用 `--directory` 指定新目录。

| Data ID | 主要配置 |
| --- | --- |
| `miosen-core-common.yml` | MySQL、Redis、JWT、租户隔离、浏览器来源 |
| `miosen-core-system.yml` | 管理服务端口、注册策略、第三方登录返回地址 |
| `miosen-core-auth.yml` | 认证服务端口、文件及分片持久目录 |
| `miosen-core-gateway.yml` | 网关端口；默认复用随代码验证的路由 |
| `miosen-core-messaging.yml` | 消息服务端口、SMTP、通知渠道加密密钥 |
| `miosen-core-miosen-standalone.yml` | 单体端口及合并后的管理、文件、通知配置 |

每个应用只读取公共文件与自己的文件。公共配置的 `miosen.config.bundle-version` 和各服务的 `miosen.config.service` 用于启动校验，不要删除。数据库为空、远程文件缺失或服务名不匹配是不同问题，应按错误信息修复，不能去掉鉴权或空库保护来启动。

## 3. 导入与检查

默认命名空间 **ID** 为 `miosen-core-dev`，分组为 `MIOSEN_CORE`。开发、测试、生产使用不同 ID；不是填控制台显示名称。不要与原产品或其他应用共用。工具拒绝向 `public` 导入。

设置 `CORE_NACOS_CONSOLE_ADDR`、`CORE_NACOS_USERNAME`、`CORE_NACOS_PASSWORD`；不设置账号密码时工具交互输入，密码不显示。控制台地址可包含明确的上下文路径，例如 `https://nacos.example.com/console`，工具不会擅自追加 `/nacos`。Python 工具直连目标，不使用系统代理，HTTPS 使用系统信任证书且不自动跳转。

```sh
python scripts/nacos_config.py apply --create-namespace
python scripts/nacos_config.py check
```

已有命名空间不受 `--create-namespace` 影响。`check` 只读，配置一致返回 `0`、存在差异返回 `1`、连接或参数错误返回 `2`。再次 `apply` 会跳过完全相同的文件；存在不同内容时，在任何配置写入之前停止。

有意更新已有配置时：

```sh
python scripts/nacos_config.py check
python scripts/nacos_config.py apply --overwrite
python scripts/nacos_config.py check
```

覆盖前自动备份旧内容到生成目录下的 `backups/`，使用 Nacos 的 MD5 比较写入保护，并逐个发布、逐个回读。跨多个 Data ID 的发布不是事务，遇到中途失败应先 `check`，核对已完成项后再重试；不要在同一命名空间并行执行安装工具。备份也含凭据，不进入 Git。Windows 请限制生成目录 ACL，Unix 下工具将文件权限设为仅当前用户读写。

需要回退时，另外准备一份完整的六个配置文件，把 `backups/` 对应批次中需要回退的旧 YAML 恢复到该目录。先核对同批次的 `target.json`，再以 `--directory` 指向回退目录运行 `check`、`apply --overwrite`、`check`。工具不自动删除本次新增的 Data ID；如需删除，应先确认没有运行中的服务依赖该配置。

## 4. 启动应用

应用每次启动只需 Nacos 的连接资料和 `nacos` profile。数据库、Redis、JWT 等已由远程配置提供，不需要再在每个终端重复配置。首次启动单体或 system 仍临时提供 `CORE_ADMIN_PASSWORD`。

PowerShell 示例：

```powershell
$env:CORE_NACOS_SERVER_ADDR = '127.0.0.1:8848'
$env:CORE_NACOS_CONSOLE_ADDR = 'http://127.0.0.1:8080'
$env:CORE_NACOS_NAMESPACE = 'miosen-core-dev'
$env:CORE_NACOS_GROUP = 'MIOSEN_CORE'
$env:CORE_NACOS_USERNAME = Read-Host 'Nacos username'
$env:CORE_NACOS_PASSWORD = Read-Host 'Nacos password' -MaskInput
$env:CORE_ADMIN_PASSWORD = Read-Host 'Initial admin password' -MaskInput
java -jar standalone/target/standalone-1.0-SNAPSHOT.jar --spring.profiles.active=nacos
```

微服务模式在各进程提供相同 Nacos 连接资料，按 system → auth、Messaging → Gateway 顺序启动，各命令追加 `--spring.profiles.active=nacos`。JAR 路径和就绪地址见[启动指南](local-start.md#微服务)。跨主机时把每个实例的 `CORE_NACOS_DISCOVERY_IP` 设为其他服务可访问的内网 IP，并配置合适的 `CORE_BIND_ADDRESS`；不能注册 `0.0.0.0`、容器不通的地址或客户端无法访问的回环地址。

也可以将[连接示例](../deploy/config/nacos-bootstrap.example.yml)复制至项目外，例如 `/etc/miosen-core/nacos-bootstrap.yml`，填写真实连接信息、限制文件读取权限，然后执行：

```sh
java -jar standalone/target/standalone-1.0-SNAPSHOT.jar --spring.profiles.active=nacos --spring.config.additional-location=file:/etc/miosen-core/nacos-bootstrap.yml
```

使用 `additional-location` 保留 JAR 内的基础配置，不要用 `spring.config.location` 替换整套配置。单体的配置名是 `core-standalone`，显式文件路径可以避免误用其他模块的 `application.yml`。

## 生效规则与验收

基础配置按启动时加载设计，导入项显式关闭热刷新。数据库连接、租户开关、签名及加密密钥等应经过协调重启；不能保证随意修改 Nacos 后每个 Bean 会即时一致。已有多租户数据不得直接关闭隔离，改密钥也不是普通配置更新。后台字典、通知模板等业务配置仍按各自数据库逻辑生效。

公共配置先加载、服务配置后加载；Nacos 远程配置覆盖随包默认值。`CORE_*` 变量用于渲染模板，不会自动覆盖远程 YAML 中已经写入的值。直接设置对应的 Spring 标准属性、命令行参数仍可能覆盖配置，排查时检查服务管理器实际注入项。不要把 Nacos 的连接凭据只放在 Nacos 自己里面，否则首次连接时无法读取。

1. `check` 确认 Data ID、命名空间 ID、分组和内容一致。
2. 启动后检查就绪、`/management/user/login` 的租户模式、管理员登录以及匿名用户列表返回 401。
3. 微服务模式在 Nacos 查看同一命名空间、分组内的四个实例；用后台「Nacos 监控」查看配置列表、服务和节点。后台只返回配置条目的元数据，不下发 YAML 正文或密钥。单体模式没有微服务注册实例是预期行为。
4. 登录后检查用户列表、菜单、通知、文件；确保通过同源前端入口调用，无需把 Nacos 暴露给浏览器。

API 版本路由由随包配置启用。每个实例设置 `CORE_API_VERSION`，注册元数据键为字面值 `API_VERSION`（YAML 使用 `"[API_VERSION]"` 保留键名），值为单个业务版本，不能填列表或 `1.0+`。网关和 Feign 使用原生版本 supplier，无匹配时不回退；Nacos 模式关闭 LoadBalancer 二次缓存，保留 Nacos 的负载均衡算法。旧调用默认 1.0.0，新版本实例不会替换这个默认。新旧实例的发布步骤和注册时序限制见[接口版本与统一授权](api-versioning.md#发布与回滚)。同一路径各版本共用一个逻辑接口与菜单绑定。

| 故障 | 处理 |
| --- | --- |
| Nacos 控制台 404 | Nacos 3 默认为 `http://host:8080/`；自定义路径要显式填写，不自动补 `/nacos` |
| 配置显示已导入但应用没读到 | 检查 `nacos` profile、命名空间 ID、`MIOSEN_CORE` 分组、文件名及应用账号权限 |
| HTTP 可通但 SDK 连接失败 | 检查 8848 对应的 9848 gRPC 端口、网络路由和访问范围 |
| 切换 Nacos 后仍访问旧地址 | 确认已激活 profile；清理外部配置中人为设置的 `spring.cloud.discovery.client.simple.instances` |
| 服务已注册但调用失败 | 检查注册 IP、监听地址、服务端口及上下文路径；保持 JWT、Redis、租户模式一致 |
| 配置变更未生效 | 本套基础配置关闭热刷新；核对差异后按维护流程重启，不声称任意属性都支持动态刷新 |

`python -m unittest discover -s scripts/tests -v` 覆盖导入保护。后端 CI 使用随仓 Compose 文件在隔离环境启动基础设施，覆盖静态和 Nacos 两种发现方式、两种应用拓扑及两个租户模式。Docker 示例不代表已验收生产集群或外部供应商。
