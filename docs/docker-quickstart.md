# Docker 单体快速开始

这套 Compose 供本机体验和开发验收。只发布管理后台的本机 HTTP 端口；MySQL、Redis 和后端仅在 Compose 网络内访问。不使用原产品数据库、现有 Redis、Nacos、云资源或外部账号。正式部署请按[部署与升级](deploy.md)配置 TLS、托管凭据和备份。

## 首次安装

1. 安装 Git、Docker Engine 28+ 和 Docker Compose 2.24+，使用 Linux 容器。执行 `docker info`、`docker compose version` 确认引擎已运行。首次源码构建需要访问 Docker 镜像仓库、Maven Central、npm 和 Ubuntu 软件源；建议为 Docker 分配至少 4 GB 内存、预留 10 GB 磁盘。
2. 将配套的 `miosen` 与 `miosen-vue` 克隆到同一个父目录，进入 `miosen`。目录名不同时，设置 `CORE_FRONTEND_DIR` 为前端仓库的绝对路径。安装或升级已发布版本时，两个仓库均检出同一个发行标签，核对 [Release 中记录的提交](release-checklist.md#版本记录)。首次构建耗时取决于镜像和依赖下载速度。
3. 运行以下命令（Bash、PowerShell 相同），等健康检查完成：

   这里不需要 `.env`。若当前目录遗留其他项目的 `.env`，先设置 `COMPOSE_DISABLE_ENV_FILE=1`（PowerShell：`$env:COMPOSE_DISABLE_ENV_FILE = '1'`；Bash：`export COMPOSE_DISABLE_ENV_FILE=1`）。

```sh
docker compose -f deploy/docker/standalone.yml up -d --build --wait --wait-timeout 300
docker compose -f deploy/docker/standalone.yml exec -T backend cat /run/miosen/credentials/CORE_ADMIN_PASSWORD
```

4. 打开 <http://127.0.0.1:5186/login>，以 `admin` 和终端显示的密码登录。初始密码仅供本次安装，勿放入日志或聊天记录。在「用户管理」确认管理员和菜单加载正常。默认关闭公开注册和租户隔离；若在空库启用租户，管理员企业编码为 `PLATFORM`。
5. 在个人资料修改密码，退出后用新密码重新登录。确认无误后移除首次安装凭据，容器重启不会重新生成初始密码，也不会修改已存在的管理员密码：

```sh
docker compose -f deploy/docker/standalone.yml run --rm --no-deps -T bootstrap retire-admin
```

体验栈生成的密码及密钥写在专用 Docker 卷内，不写入源文件、镜像、站点静态资源或 Compose 的环境变量配置。应用以非 root 用户读取自己的凭据，不挂载 MySQL root 密码。Docker 管理权限可以访问本机容器和卷，只授予可信人员。

## 停止、恢复和数据

```sh
docker compose -f deploy/docker/standalone.yml down
docker compose -f deploy/docker/standalone.yml up -d --wait --wait-timeout 300
```

普通 `down` 不删除命名卷。MySQL、Redis、本地上传文件和密钥卷分别持久保存。备份和恢复时，配套保存数据库、上传文件、凭据和所用代码版本；不要单独清除或复制某个凭据卷。`down --volumes` 会删除本项目的数据和密钥，仅在明确要销毁本地体验环境时使用。不要挂载其他环境的数据卷。

端口 `5186` 被占用时，可在同一个终端设置 `$env:CORE_WEB_PORT = '5187'`（PowerShell）或 `export CORE_WEB_PORT=5187`（Bash），再运行启动命令并访问 `5187`。需要独立测试环境时，在所有 Compose 命令中用同一个 `--project-name`，并分配独立端口。仅当新环境尚未产生数据时设置 `CORE_TENANCY_ENABLED=true`；开通公开注册另需 `CORE_REGISTRATION_ENABLED=true`，多租户自助开通还需 `CORE_TENANT_SELF_SERVICE_ENABLED=true`。

## 排查

| 现象 | 处理 |
| --- | --- |
| 报前端 `context` 或 Dockerfile 不存在 | 检查两个仓库是否同级、名称是否为 `miosen-vue`，以及前端是否检出了包含 `deploy/docker/Dockerfile` 的配套版本。 |
| 构建下载失败 | 检查 Docker 引擎和构建容器能否访问上述软件源。网络修复后重新运行 `up --build`，不必删卷。 |
| 容器未就绪或返回 502 | 用 `docker compose -f deploy/docker/standalone.yml ps -a` 和 `docker compose -f deploy/docker/standalone.yml logs --tail=100 bootstrap mysql redis backend web` 定位失败服务。`bootstrap` 以代码 `0` 退出是正常的。共享日志前先去掉账号、连接串和其他敏感信息。 |
| 已改密后找不到初始密码文件 | 这是退役后的预期状态；仍使用改后的密码，查看卷保留情况，不要尝试通过重启重置账号。 |
| 已有本地 MySQL 或 Redis | 体验栈不发布这两个端口，也不读取现有数据。需要调试代码时走[源码启动](local-start.md)，只启动[开发基础设施](../deploy/docker/compose.yml)。 |

仓库分发源码和构建说明，不发布预构建应用镜像。双仓 CI 在 Linux runner 上运行；Windows 和 macOS 需使用 Docker Desktop 的 Linux 容器模式。升级时先备份，检出明确配对的前后端版本，再执行构建和启动命令。
