# 配置索引

框架不依赖原产品的配置或账号。先选一种运行方式，再确定由谁提供配置；不要把同一项同时维护在终端、YAML 和 Nacos 中。凭据请放在安装者控制的环境或文件中，不提交到 Git。

| 场景 | 配置放在哪里 | 入口 |
| --- | --- | --- |
| 体验完整后台 | Compose 为本次安装生成凭据；终端可覆盖站点端口和安装模式 | [Docker 快速开始](docker-quickstart.md)、[`standalone.yml`](../deploy/docker/standalone.yml) |
| 原生单体／静态微服务 | 进程环境变量或项目外 YAML | [本地启动](local-start.md)、[`local-runtime.example.yml`](../deploy/config/local-runtime.example.yml) |
| 使用 Nacos | 本机仅提供连接配置；公共配置与对应服务的 Data ID 由 Nacos 提供 | [Nacos 配置](nacos.md)、[`nacos-bootstrap.example.yml`](../deploy/config/nacos-bootstrap.example.yml) |
| 前端联调／部署 | Vite 开发代理或 Nginx 同源反代 | [前端部署说明](https://github.com/Mint-Blue-Lemon/miosen-vue/blob/main/docs/deploy-and-test.md) |

## 原生进程

下列默认值来自 [`core-common.yml`](../framework/src/main/resources/core-common.yml) 和应用配置；Nacos 渲染值与 Compose 使用的连接地址以各自模板为准。

| 变量 | 默认值或约束 | 使用说明 |
| --- | --- | --- |
| `CORE_DB_URL`、`CORE_DB_USER`、`CORE_DB_PASSWORD` | `127.0.0.1:3306/miosen_core`、`miosen_core`、无密码默认值 | 首装使用独立空库。远程数据库使用受信证书及 `sslMode=VERIFY_IDENTITY`，不要将 MySQL 端口暴露到公网。 |
| `CORE_REDIS_HOST`、`CORE_REDIS_PORT`、`CORE_REDIS_PASSWORD`、`CORE_REDIS_DATABASE` | `127.0.0.1`、`6379`、不使用密码、`0` | 所有服务使用同一连接；外部 YAML 和 Nacos 渲染示例选择 `1`，使用前确认空闲。Compose 体验栈使用自己的 Redis。 |
| `CORE_JWT_SECRET` | 必填，Base64 解码后至少 32 字节 | 同一环境的后端共用并在重启时保留；更换会使已签发令牌失效。 |
| `CORE_ADMIN_PASSWORD` | 无默认值，12 至 72 个 UTF-8 字节，不含首尾空格 | 仅向首次初始化的单体或 system 提供。不会重置已有管理员。Compose 初始密码从专用卷获取；不要写入 Nacos。 |
| `CORE_TENANCY_ENABLED` | `false` | 只对空库选定模式；各服务必须一致。启用时平台管理员的企业编码为 `PLATFORM`。 |
| `CORE_REGISTRATION_ENABLED`、`CORE_TENANT_SELF_SERVICE_ENABLED` | 均为 `false` | 开放密码注册需启用第一个；允许自助创建企业时还需开启租户模式和第二个。正式开放注册前单独评估验证及防滥用。 |
| `CORE_BIND_ADDRESS` | `127.0.0.1` | 同机反代保留回环；跨主机仅监听受控内网并限制入口。 |
| `CORE_STANDALONE_PORT`、`CORE_GATEWAY_PORT` | 均为 `18091` | 两种拓扑二选一。修改入口后同步修改 Vite 或 Nginx 的上游。 |
| `CORE_AUTH_PORT`、`CORE_SYSTEM_PORT`、`CORE_MESSAGING_PORT` | `18092`、`18093`、`18094` | 仅微服务原生拓扑需要。不要对公网开放。 |
| `CORE_AUTH_URI`、`CORE_SYSTEM_URI`、`CORE_MESSAGING_URI`、`CORE_GATEWAY_URI` | 上述服务的 `http://127.0.0.1:<端口>` | 仅默认静态发现使用；修改服务监听端口或部署地址后，同步修改调用方。不要在 URI 中追加业务前缀。 |
| `CORE_ALLOWED_ORIGINS` | 本机 `localhost` 与 `127.0.0.1` 来源 | 正式环境设置浏览器访问的确切 HTTPS 来源，包含协议和非默认端口（如有），不加路径。多个来源用逗号分隔。 |
| `CORE_FRONTEND_URL` | `http://localhost:5186` | 第三方登录完成后的前端返回地址；正式环境使用反代后的 HTTPS 站点。不是 Nacos 控制台或应用监听地址。 |
| `CORE_UPLOAD_DIR`、`CORE_UPLOAD_CHUNK_DIR` | `./data/uploads`、`./data/chunks` | 由单体或 auth 读写。正式部署使用持久绝对路径，重启、升级时保留目录。默认本地下载链接不适合私有附件。 |
| `CORE_NOTIFY_MASTER_KEY` | 不预置；配置外部通知渠道前设独立 32 字节 Base64 密钥 | 单体或 Messaging 用于保护渠道凭据，不复用 JWT 密钥；不可只替换密钥后继续读取原密文。 |
| `CORE_MAIL_HOST`、`CORE_MAIL_PORT`、`CORE_MAIL_USERNAME`、`CORE_MAIL_PASSWORD`、`CORE_MAIL_AUTH`、`CORE_MAIL_TLS`、`CORE_MAIL_FROM` | 默认 SMTP 地址为 `localhost:25`，不启用 SMTP 认证和 STARTTLS | 对应单体或 Messaging 的 Spring Mail 配置；使用平台通知渠道的独立配置时，仍由安装者核对渠道、模板和测试收件人。不影响本地站内信。 |

若使用外部 YAML，把[示例](../deploy/config/local-runtime.example.yml)复制到项目外的受控目录，填写实际值。文件应仅允许运行账号读取。`spring.config.additional-location` 保留 JAR 默认配置；不要使用 `spring.config.location` 替换整套配置。Linux 示例：

```sh
java -jar standalone/target/standalone-1.0-SNAPSHOT.jar --spring.config.additional-location=file:/etc/miosen-core/runtime.yml
```

Windows 可使用绝对路径，例如 `--spring.config.additional-location=file:/C:/miosen-config/runtime.yml`；含空格的参数在终端中整体加引号。初始化完成后移除 `CORE_ADMIN_PASSWORD`，不要变更其余密钥或删除数据卷。Spring 标准属性也可覆盖文件配置，排查时同时检查对应服务运行环境中的旧变量。连接 Nacos 时，终端的 `CORE_*` 变量用于渲染模板，不会自动覆盖模板里已经写死的远程属性。

## Nacos 与 Compose 专用配置

| 变量 | 适用范围 |
| --- | --- |
| `CORE_NACOS_SERVER_ADDR`、`CORE_NACOS_CONSOLE_ADDR` | Nacos SDK 地址默认 `127.0.0.1:8848`，控制台地址默认 `http://127.0.0.1:8080`；不能混用。 |
| `CORE_NACOS_NAMESPACE`、`CORE_NACOS_GROUP`、`CORE_NACOS_USERNAME`、`CORE_NACOS_PASSWORD` | 启动时读取的连接信息。示例命名空间 ID 为 `miosen-core-dev`，分组为 `MIOSEN_CORE`；正式环境用独立命名空间与专用账号。 |
| `CORE_NACOS_DISCOVERY_IP` | 微服务注册的内网访问地址；单体不会注册。不要将回环作为跨主机发现地址。 |
| `CORE_NACOS_AUTH_TOKEN`、`CORE_NACOS_IDENTITY_VALUE` | 仅 `deploy/docker/nacos.yml` 的 Nacos 服务器签名／身份，不是应用 JWT 或控制台登录密码。 |
| `CORE_WEB_PORT`、`CORE_FRONTEND_DIR` | 完整 Compose 的本机站点端口（默认 `5186`）和前端构建目录（默认与后端仓库同级的 `miosen-vue`）。 |
| `CORE_MYSQL_PORT`、`CORE_REDIS_PORT` | 独立开发基础设施 Compose 的宿主机端口。更改 MySQL 端口时同步更新 `CORE_DB_URL`；不影响完整 Compose 的内部端口。 |

激活 `nacos` profile 后，应用先拉取公共 Data ID，再拉取本服务 Data ID；静态发现不再兜底。运行中修改 Nacos 不会热刷新这些基础配置。导入命令、权限和检查步骤见 [Nacos 配置](nacos.md#生效规则与验收)。
