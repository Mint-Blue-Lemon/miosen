# Miosen

**一个可单机交付、也可拆成微服务的 Java 企业后台基础框架。** 你负责业务流程，Miosen 提供登录、组织、角色、菜单、接口权限、文件和通知。它适合要做自有业务的团队：先用一个 Java 进程交付后台；以后把认证、系统管理和消息拆开部署时，仍用同一套 Vue 页面、API 路径和权限关系。

本仓是 Java 21 / Spring Boot 后端，配套 [Vue 3 管理端 `miosen-vue`](https://github.com/Mint-Blue-Lemon/miosen-vue) 独立维护。由**广州森见未来数字科技有限公司**发起，源码采用 [Apache-2.0](LICENSE)。

[快速启动](#快速启动) · [界面实拍](#界面实拍) · [选型对照](#选型对照) · [动态菜单与接口授权](#动态菜单与接口授权) · [内置功能](#内置功能) · [部署架构](#部署架构) · [二次开发](#二次开发) · [参与共建](#招募开源共建伙伴)

## 为什么选 Miosen

- **先用一个后端，按需拆成服务。** 开发期用单体，不用先搭网关或 Nacos。以后把认证、系统管理、消息分开部署，浏览器仍访问 `/common`、`/management`、`/messaging`，已配置的角色和菜单不用重建。两种方式的进程、端口和调用路径见[部署架构](#部署架构)。
- **同一个页面，可分别授予查看和操作权限。** 后端按服务名、HTTP 方法、路径登记接口；管理员在后台绑定页面或按钮、为角色分配菜单。前端用授权树生成路由和按钮，服务端仍独立检查调用。[实拍与操作指南](#动态菜单与接口授权)用空库自带的「我的通知」演示。
- **部门和租户解决不同的问题。** 一家公司可只用角色和部门范围；多家企业共用系统时，可在新环境开启租户隔离，明确哪些表属于企业。用户、部门等租户表与平台菜单、按收件人读取的站内信不是同一种数据。关闭租户隔离也不会关闭角色权限。[数据归属与配置](#运行配置)
- **交付从空库验证，不靠演示库。** Liquibase 建表并写入基础菜单和接口关系，首次启动创建管理员，没有预置客户数据或通用密码。前后端按提交配对，从空库用真实浏览器验证登录、动态菜单、权限边界和文件上传下载。[验收与发布](#验证与发布)

## 选型对照

登录、角色和菜单并不是 Miosen 独有的能力。选哪个项目，更取决于你希望**哪些事情自己做，哪些直接拿来用**：

| 你最想解决的问题 | 建议先看 |
| --- | --- |
| 业务模型要自己写，但同一套后台既要能单机交付，也要能拆开部署；权限要能从页面追到接口 | **Miosen**。先跑单体，用一个真实业务模块验证角色、接口和数据范围，再决定是否拆服务。 |
| 主要工作是从已有数据表快速生成 CRUD 页面、控制器和 SQL | [RuoYi-Vue（若依）](https://github.com/yangzongzhuan/RuoYi-Vue#readme) 把代码生成器作为内置工具。Miosen 提供[手工接入业务模块的示例](#二次开发)，不附带代码生成器。 |
| 上线前就需要现成的审批工作流、商城或 ERP 模块 | [芋道 `ruoyi-vue-pro`](https://github.com/YunaiV/ruoyi-vue-pro#readme) 的标准版列有这些业务模块。Miosen 开源的是管理基础框架，不交付这些业务系统。 |

## 界面实拍

以下页面由配套 `miosen-vue` 实际渲染，后端运行单体模式，数据库从空库初始化。截图不含生产账号、客户数据或凭据。演示环境开启了租户隔离，因此登录页多一个「企业编码」；默认单组织安装不显示此字段。点击图片可查看原图。

| 登录与租户识别 | 组织与角色 |
| --- | --- |
| [![登录表单，启用租户时显示企业编码](docs/assets/preview-sign-in.png)](docs/assets/preview-sign-in.png) | [![角色管理，左侧是组织树，右侧显示角色及数据范围](docs/assets/preview-role-management.png)](docs/assets/preview-role-management.png) |
| 登录页读取后端配置，无需为租户模式单独打包前端。 | 同一组织内，角色的数据范围与功能权限分开配置。 |

**菜单授权。** 在左侧选择角色或用户，右侧查看授权树。永久角色授权请到「角色管理 → 分配菜单」；「菜单授权」用于查看和管理限时权限或个人例外。

[![菜单授权：左侧选择授权对象，右侧按树查看权限](docs/assets/preview-menu-authorization.png)](docs/assets/preview-menu-authorization.png)

## 动态菜单与接口授权

**动态的是授权关系，不是接口或页面代码。** Controller 和 Vue 组件由开发者实现。接口登记后，管理员可在后台调整「哪个角色能进哪个页面、能按哪个按钮、能调用哪些接口」，不需要为每次授权重新构建或部署。

```text
用户 → 角色 → 页面或按钮 → 已绑定的 API
                 └─ 前端路由或按钮显示
```

### 一个页面，两种权限

例如新建「通知只读」角色，只给「我的通知」页面，不给子按钮「标为已读」。同一个账号能打开页面并查通知，不能批量标记已读：

| 授权节点 | 绑定的接口 | 通知只读 |
| --- | --- | --- |
| 「我的通知」页面 | `GET /messaging/notification/list` | 可查看本人通知 |
| 「标为已读」按钮 | `PUT /messaging/notification/read/all` | 无按钮，接口也拒绝请求 |

1. **接口管理 → 同步接口**：按服务名、请求方法、路径核对记录；需要角色控制的接口设为「菜单授权」，不要设为「登录可用」或「公开」。
2. **菜单管理 → 编辑 → 绑定接口**：查询接口绑在页面，写接口绑在对应按钮。先在「选择接口」里确定，再保存外层菜单。
3. **角色管理 → 分配菜单**：勾选需要的页面和按钮，把角色分给测试账号，再用普通账号登录验证。

[![接口管理：通知查询和标记已读分别登记](docs/assets/dynamic-api-catalog.png)](docs/assets/dynamic-api-catalog.png)

[动态菜单与接口授权指南](docs/dynamic-menu-api.md)包含绑定和角色分配实拍、普通账号验证步骤、三种接口策略、单体与网关的鉴权位置，以及「菜单可见却返回 403」的排查顺序。部分接口还有额外限制，例如删除平台字典仍要求平台管理员身份，绑定按钮不会解除这类限制。

同一路由的新旧业务版本共用一条接口和一份菜单授权，后台可以查看各版本定义及修订。请求版本通过 Spring Framework 7 映射和 LoadBalancer 原生能力选择实例，Nacos 提供实例元数据；旧客户端默认保持 1.0，新版本不会要求管理员复制菜单。配置和发布限制见[接口版本与统一授权](docs/api-versioning.md)。

## 内置功能

| 功能域 | 可以做什么 | 开箱状态 |
| --- | --- | --- |
| 登录与会话 | 密码登录、图片验证码、Access Token 和 Refresh Token、退出登录 | 首次安装创建管理员，不内置密码。普通用户自助注册默认关闭 |
| 组织与人员 | 用户、部门树、角色、用户授权、角色菜单与部门数据范围 | 初始化默认组织、平台管理员角色、普通成员角色 |
| 菜单与接口 | 管理分组、页面和按钮；登记 API，并设置访问类型或绑定菜单、按钮 | 初始接口策略和菜单关联随数据库迁移创建 |
| 租户隔离 | 管理企业、按 `tenant_id` 隔离指定数据、按策略邀请或开通企业 | 默认单组织。租户隔离与自助建企业是不同的开关 |
| 字典与参数 | 维护枚举、状态标签和运行参数 | 初始化框架使用的字典项，可继续添加业务字典 |
| 文件与存储 | 配置存储策略、上传、查看和下载文件 | 默认本地存储；配置阿里云 OSS 后走前端凭证直传 |
| 通知 | 查看本人通知、标记已读；平台维护业务通知、模板、渠道和投递记录 | 站内信无需供应商；邮件、短信需配置各自渠道 |
| 运维与审计 | 查看登录日志、操作日志、服务状态、Redis 和连接池信息 | 默认拓扑不接 Nacos，不会产生 Nacos 服务数据 |
| 第三方登录 | 配置提供方、授权回调及账号绑定 | 可选，默认不预置提供方账号、密钥或回调域名 |

框架仓库不包含原产品的 AI 研发、项目沙盒、模板中心、订阅和订单支付，也不分发现网账号、凭据、上传文件或生产数据。结构和基础种子与原产品数据库分开维护，见[拆分边界](docs/release-boundary.md)。

## 快速启动

首次体验选**单体模式**：一个后端进程提供认证、系统管理和消息接口。不需要 Gateway、Nacos、Kubernetes 或外部渠道账号。

### Docker 快速体验（推荐）

安装 Git 和支持 Linux 容器的 Docker（Engine 28+、Compose 2.24+，Windows/macOS 可使用 Docker Desktop）。首次构建需要联网下载基础镜像及 Maven、npm 依赖。不需要在宿主机安装 JDK、Maven、Node.js、MySQL 或 Redis。

从同一父目录克隆两个仓库即可体验当前 `main`，不需要切换到 PR 分支。部署已发布版本时，两仓应检出同号发行标签，并核对 [Release 配对记录](docs/release-checklist.md#版本记录)；不把不断更新的 `main` 当成固定版本。

```sh
git clone https://github.com/Mint-Blue-Lemon/miosen.git
git clone https://github.com/Mint-Blue-Lemon/miosen-vue.git
```

在后端仓库根目录启动：

```sh
cd miosen
docker compose -f deploy/docker/standalone.yml up -d --build --wait --wait-timeout 300
docker compose -f deploy/docker/standalone.yml exec -T backend cat /run/miosen/credentials/CORE_ADMIN_PASSWORD
```

首次启动自动建库、运行 Liquibase、配置菜单与接口权限并创建 `admin`。在 <http://127.0.0.1:5186/login> 使用上一步终端显示的随机初始密码登录。不需要 `.env`，没有固定默认密码。首次登录后请改密并按[说明清除引导密码文件](docs/docker-quickstart.md#首次安装)。端口冲突、保留数据和排错见 [Docker 单体快速开始](docs/docker-quickstart.md)。

### 源码开发

已有 MySQL 和 Redis、需要断点调试或前端热更新时，使用下面的原生启动方式。后端 JAR 不包含前端静态文件。

#### 1. 准备环境

| 软件 | 本地运行要求 | 检查 |
| --- | --- | --- |
| JDK | 21 | `java -version` |
| Maven | 3.9.x，确认其使用 JDK 21 | `mvn -v` |
| MySQL | 推荐 8.4，使用独立空库和账号 | `mysql --version` |
| Redis | CI 使用 7.4；为本环境留出独立实例或未占用的逻辑库 | `redis-cli ping`（使用相同的连接配置） |
| Node.js 与 npm | 仅源码运行前端时需要，推荐 Node.js 24.x；最低小版本以[配套前端安装说明](https://github.com/Mint-Blue-Lemon/miosen-vue#快速启动)为准 | `node -v`、`npm -v` |

从同一父目录克隆两个仓库。验收或部署使用[已配对的提交](docs/release-checklist.md)；试跑尚未合并的变更时，先检出对应 PR 的提交。

```sh
git clone https://github.com/Mint-Blue-Lemon/miosen.git
git clone https://github.com/Mint-Blue-Lemon/miosen-vue.git
cd miosen
```

#### 2. 建立空库

示例使用本机 MySQL（`127.0.0.1:3306`）。以 MySQL 管理员身份执行以下 SQL，将密码占位符替换为新生成的数据库账户密码。不要在原产品数据库或任何已有应用数据的库中安装。

```sql
CREATE DATABASE miosen_core CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'miosen_core'@'localhost' IDENTIFIED BY '<独立随机密码>';
GRANT ALL ON miosen_core.* TO 'miosen_core'@'localhost';
```

启动本地 Redis。示例选用逻辑库 `1`，已占用时换一个空闲逻辑库。只需建空库，**不需要手动执行迁移 SQL**。应用在首次启动中自动建表，并初始化默认组织、角色、菜单、接口权限、字典和本地存储，不导入历史用户。

#### 3. 注入启动配置

在稍后运行 Java 的同一个终端设置环境变量。`CORE_DB_PASSWORD` 填上一步的数据库账户密码；`CORE_ADMIN_PASSWORD` 是单独设置的首次登录密码（12 至 72 个 UTF-8 字节，无首尾空格）。Redis 启用了认证时，还要设置 `CORE_REDIS_PASSWORD`。不需要创建 `.env`。

**PowerShell 7.2+**

```powershell
$env:CORE_DB_USER = 'miosen_core'
$env:CORE_DB_PASSWORD = Read-Host 'MySQL password' -MaskInput
$env:CORE_ADMIN_PASSWORD = Read-Host 'Initial admin password' -MaskInput
$env:CORE_REDIS_DATABASE = '1'
$bytes = [Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
$env:CORE_JWT_SECRET = [Convert]::ToBase64String($bytes)
```

**Bash（需 OpenSSL）**

```bash
export CORE_DB_USER=miosen_core CORE_REDIS_DATABASE=1
read -rsp 'MySQL password: ' CORE_DB_PASSWORD; echo
read -rsp 'Initial admin password: ' CORE_ADMIN_PASSWORD; echo
export CORE_DB_PASSWORD CORE_ADMIN_PASSWORD
export CORE_JWT_SECRET="$(openssl rand -base64 32)"
```

仅在初次配置时生成 `CORE_JWT_SECRET`，后续重启沿用同一份密钥。在受控配置中保存它，不写进 Git 或前端文件。同一部署的后端进程必须使用相同的密钥与 Redis 逻辑库。

#### 4. 构建并运行后端

在 `miosen` 根目录运行：

```sh
mvn -pl standalone -am verify
java -jar standalone/target/standalone-1.0-SNAPSHOT.jar
```

等应用启动后，在另一个终端检查就绪状态和登录配置（Windows 可用 `curl.exe`）：

```sh
curl -fsS http://127.0.0.1:18091/actuator/health/readiness
curl -fsS http://127.0.0.1:18091/management/user/login
curl -i http://127.0.0.1:18091/management/user/page
```

依次应看到 `status: UP`、登录配置 `code: 200`（默认 `data.tenantEnabled: false`），以及匿名查询用户列表被拒绝（HTTP `401`）。如果只看到 `Started` 日志、但接口仍失败，先看[常见问题](#常见问题)。

#### 5. 启动前端并登录

在 `miosen` 的同级 `miosen-vue` 目录另开一个终端：

```sh
npm ci
npm run dev
```

打开 <http://127.0.0.1:5186/login>，账号为 `admin`，密码为本次安装的 `CORE_ADMIN_PASSWORD`。默认不填写企业编码；如果用新库开启了租户隔离，平台管理员登录时填写 `PLATFORM`。开发代理默认使用 `127.0.0.1:18091`，仅当修改了后端入口时才需要设置 `VITE_API_PROXY_URL`。

### 首次登录后

1. 在 **系统管理 → 组织与权限 → 用户管理** 确认可以查到 `admin`，再打开「角色管理」查看默认组织和管理员角色。
2. 打开「接口管理」，按[授权实例](#一个页面两种权限)查看通知接口。新增自己的业务菜单前，先理解页面、按钮和接口是三层配置。
3. 打开「我的通知」及「文件管理」。新库没有通知是正常状态；可用一份无敏感内容的文件验证上传和下载，无需配置 OSS。
4. 修改首次管理员密码并重新登录。源码启动完成后可移除 `CORE_ADMIN_PASSWORD`；容器安装按[首装指南](docs/docker-quickstart.md#首次安装)退役初始密码文件。保留数据库、JWT 密钥及上传目录；重启不会重置管理员密码。

## 部署架构

| | 单体（推荐起步） | 微服务 |
| --- | --- | --- |
| Java 进程 | 1 个：`standalone` | 4 个：`Gateway`、`system`、`auth`、`Messaging` |
| 前端访问入口 | 单体 `127.0.0.1:18091` | 网关 `127.0.0.1:18091` |
| 模块间调用 | Spring Bean 进程内调用，不经过 Feign 或网关 | Feign 与静态服务发现，跨服务请求校验签名 |
| Nacos | 可选，只读取远程配置 | 可选，启用后同时使用配置管理和服务发现 |
| 数据初始化 | 单体执行 Liquibase 和首位管理员初始化 | `system` 负责，先等待它就绪 |
| 适用场景 | 本地开发、单机部署、希望减少运行单元 | 需要独立发布、监控或扩展各服务 |

```mermaid
flowchart LR
    WEB["miosen-vue / Nginx"] -->|单体| APP["standalone: auth + system + Messaging"]
    WEB -->|微服务| GW["Gateway"]
    GW -->|/common| AUTH["auth"]
    GW -->|/management| SYS["system"]
    GW -->|/messaging| MSG["Messaging"]
    APP --> DATA["MySQL + Redis"]
    AUTH --> DATA
    SYS --> DATA
    MSG --> DATA
    GW --> CACHE["Redis 策略索引与会话"]
```

两种方式选一种运行。对外都使用 `/common`（认证、文件）、`/management`（管理）和 `/messaging`（通知），接口权限仍归属原服务名，前端不需要切换构建产物。两种方式都使用同一套框架数据结构，但**不要让两套拓扑同时写入同一环境**。

### 模块导航

| 模块 | 主要职责与入口 |
| --- | --- |
| [`standalone/`](standalone/) | `StandaloneApplication` 聚合认证、管理和消息模块；`StandaloneWebConfig` 保留路由前缀，`LocalServiceClients` 提供进程内实现 |
| [`Gateway/`](Gateway/) | 微服务入口，认证、读取接口策略、转发带有签名的可信请求 |
| [`auth/`](auth/) | 会话、验证码、API 密钥与文件上传下载 |
| [`system/`](system/) | 管理登录入口、用户/角色/部门、租户、菜单接口权限、字典、参数及第三方登录配置 |
| [`Messaging/`](Messaging/) | 站内信、通知配置、渠道账号与模板、投递记录 |
| [`framework/`](framework/) | 安全过滤器、服务间调用约定、租户与部门权限拦截器、共享配置 |
| [`Entity/`](Entity/) | 共享实体、请求和响应模型；`BaseEntity` 提供 `tenantId` 等公共字段 |
| [`db-migration/`](db-migration/) | 以 [`db/core/master.xml`](db-migration/src/main/resources/db/core/master.xml) 管理框架表、默认目录和授权种子 |
| [`deploy/`](deploy/) | Nacos 配置模板、外部 YAML 示例及本地 MySQL、Redis、Nacos 容器配置 |
| [`scripts/nacos_config.py`](scripts/nacos_config.py) | 生成环境配置、导入 Nacos、检查差异与覆盖前备份 |

项目以 [`pom.xml`](pom.xml) 固定 Java 21、Spring Boot 4、Spring Cloud 2025.1 及 MyBatis-Plus 3.5 系列，表结构由 Liquibase 管理，缓存和会话依赖 Redis。配套前端使用 Vue 3、TypeScript、Vite、Element Plus 和 Pinia。

### 微服务启动

在后端运行 `mvn verify`。按下表分别开终端启动；各终端都要提供相同的基础环境变量。先等 `system` 就绪，再启动 `auth` 和 `Messaging`，最后启动 `Gateway`。

| 顺序 | 启动命令 | 就绪路径（本机） |
| --- | --- | --- |
| 1 | `java -jar system/target/system-1.0-SNAPSHOT-exec.jar` | `:18093/management/actuator/health/readiness` |
| 2 | `java -jar auth/target/auth-1.0-SNAPSHOT-exec.jar` | `:18092/common/actuator/health/readiness` |
| 2 | `java -jar Messaging/target/Messaging-1.0-SNAPSHOT-exec.jar` | `:18094/messaging/actuator/health/readiness` |
| 3 | `java -jar Gateway/target/Gateway-1.0-SNAPSHOT.jar` | `:18091/actuator/health/readiness` |

`system`、`auth`、`Messaging` 的普通 JAR 供单体依赖，微服务运行 `-exec.jar`。静态服务地址与端口的对应关系见[启动指南](docs/local-start.md#微服务)。生产环境的 HTTPS、同源反代、备份及拓扑切换见[部署与升级](docs/deploy.md)。

## 运行配置

基础默认值以 [`core-common.yml`](framework/src/main/resources/core-common.yml) 为准；单体专属值在 [`core-standalone.yml`](standalone/src/main/resources/core-standalone.yml)，微服务各自从模块的 `application.yml` 读取配置。

**需要集中管理配置时，启用 `nacos` profile。** 仓库提供公共、system、auth、gateway、messaging 和单体共六个 Data ID 模板。按 [Nacos 配置指南](docs/nacos.md)生成、导入和回读检查后，应用只需提供 Nacos 连接资料；首次初始化额外提供管理员密码。单体只读取远程配置，微服务同时启用注册发现。基础配置修改后协调重启，不支持随意热切换租户或签名密钥。

不使用 Nacos 时，可将 [`local-runtime.example.yml`](deploy/config/local-runtime.example.yml)填写后放在项目外，通过 `--spring.config.additional-location=file:/etc/miosen-core/runtime.yml`加载。已有的环境变量方式继续可用；两种方式都不要求 `.env`。本地缺少 MySQL、Redis 时提供[独立持久卷的容器示例](deploy/docker/compose.yml)。

| 配置 | 默认值或用途 |
| --- | --- |
| `CORE_DB_URL`、`CORE_DB_USER`、`CORE_DB_PASSWORD` | 默认连接本地 `miosen_core` 库、使用 `miosen_core` 用户；没有默认数据库密码 |
| `CORE_REDIS_HOST`、`CORE_REDIS_PORT`、`CORE_REDIS_DATABASE`、`CORE_REDIS_PASSWORD` | 默认 `127.0.0.1:6379`、逻辑库 `0`、无密码。不同环境不能共用一个逻辑库 |
| `CORE_JWT_SECRET`、`CORE_ADMIN_PASSWORD` | 签名密钥使用至少 32 字节随机值的 Base64；管理员密码只在初次安装时使用 |
| `CORE_TENANCY_ENABLED` | 默认 `false`。启用时登录页从 `GET /management/user/login` 的 `tenantEnabled` 感知并显示企业编码 |
| `CORE_REGISTRATION_ENABLED`、`CORE_TENANT_SELF_SERVICE_ENABLED` | 都默认关闭。新部署要开放用户自助创建企业时，须同时打开两项和租户隔离 |
| `CORE_BIND_ADDRESS`、`CORE_STANDALONE_PORT`、`CORE_GATEWAY_PORT` | 默认绑定 `127.0.0.1`；单体和网关默认端口都是 `18091` |
| `CORE_UPLOAD_DIR`、`CORE_UPLOAD_CHUNK_DIR` | 默认 `./data/uploads`、`./data/chunks`（相对于进程工作目录）；生产请使用持久化目录 |
| `CORE_ALLOWED_ORIGINS`、`CORE_FRONTEND_URL` | 分别约束允许的浏览器来源、第三方登录完成后的前端返回入口；线上配置实际 HTTPS 地址 |
| `CORE_NOTIFY_MASTER_KEY` | 保存外部通知渠道凭据前配置：32 字节随机值的 Base64；与 JWT 密钥分别管理，备份时保留 |

**租户与部门不是一回事。** 租户约束企业间可见数据，部门范围决定同一组织内角色能看到哪些记录。关闭租户隔离不等于关闭角色或部门权限。应在新环境决定是否启用租户隔离；已有多个企业的数据时，不能靠改开关把库转换为单组织。平台字典、全局菜单及站内通知有各自的授权边界；站内通知按接收用户隔离，不添加租户过滤。

**外部集成按需启用：**

| 集成 | 后台入口和验收 |
| --- | --- |
| 本地文件 | 「存储配置」的默认策略。确认单体或 `auth` 对上传目录有读写权限，在「文件管理」上传并重新下载同一文件 |
| 阿里云 OSS | 在「存储配置」添加并启用 OSS 策略，配置对象存储权限和浏览器 CORS。前端先获取直传策略，再上传并登记文件；不要把 AccessKey 写到前端 |
| 站内信、邮件、短信 | 在「通知维护」按业务编码维护模板、变量和渠道；邮件、短信先配置渠道账号与模板，触发业务事件后核对投递日志和实际收件。站内信在接收人的「我的通知」查看 |
| 第三方登录 | 在「第三方登录」配置并启用供应商，为该供应商登记后端 HTTPS 回调，同时配置 `CORE_FRONTEND_URL`；用独立账号走一次登录、绑定与回跳 |

空库不会预置第三方账号或发送凭据。邮件、短信、OSS 和第三方回调须在部署环境单独验收；基础 CI 不替代真实供应商联调。

## 二次开发

以**字典管理**为例：后端 [`DictTypeController`](system/src/main/java/com/eighteenChen/controller/DictTypeController.java) 的分页路由为 `system / GET /management/dict/type/page`，前端页面的 `page_path` 是 `system/dict/index`，菜单和 API 的关系来自 [`002-directory.sql`](db-migration/src/main/resources/db/core/002-directory.sql) 和 [`003-permissions.sql`](db-migration/src/main/resources/db/core/003-permissions.sql)。两种启动方式都能用这一组配置。

角色通过 `sys_role_menu` 获得菜单或按钮，后者通过 `sys_menu_api` 关联 `sys_api` 中的路由记录。管理端用 `/management/user/getUserMenus` 拉取菜单树；调用接口时仍按实际方法、路径及授权判断。

1. **写接口。** 在业务模块的 `com.eighteenChen.controller` 下编写 Controller，用 `@Operation` 描述用途。接口按「服务名 + HTTP 方法 + 完整下游路径」登记；单体的应用名不替代 `auth`、`system`、`messaging`。用「接口管理」查看登记结果，Swagger 默认不对外开放。
2. **配置授权。** `perm_type=0` 要求菜单或按钮授权，`1` 只要求已登录，`2` 允许匿名，仅用于明确需要公开的接口。同步出的记录不等同于业务授权：检查初始策略，并对敏感接口绑定对应菜单或按钮，再分配给角色。不要通过全局白名单解决 `401` 或 `403`。
3. **接入前端。** 在 `miosen-vue/src/views/` 增加页面，`page_path` 填相对路径（如 `system/dict/index`，不带 `.vue`）。菜单控制可见页面，按钮控制操作入口，API 仍在后端鉴权；三处都要验证。
4. **定义数据归属。** 若数据属于租户，在表中增加 `tenant_id`，复用 `BaseEntity`，并把表加入 [`TenantProperties`](framework/src/main/java/com/eighteenChen/framework/mybatis/config/TenantProperties.java) 的租户表配置。租户身份从服务端会话获取；仅加字段或前端查询条件，不会自动隔离数据。若数据是平台共享的，按平台角色、资源归属或接收用户授权。
5. **写迁移及测试。** 新增结构、菜单或授权使用新的 Liquibase changeset，不改已经执行的文件。分别验证管理员、未授权角色和匿名访问；有租户时再用两个企业验证数据不串。接口同步与新增模块的约定见[扩展指南](docs/extending-core.md)。

## 常见问题

| 现象 | 排查方法 |
| --- | --- |
| MySQL `Access denied` 或提示 `using password: NO` | 检查 Java 所在终端或服务进程是否注入了 `CORE_DB_PASSWORD`，再用同一地址、用户和库从 MySQL 客户端确认认证。容器内的 `127.0.0.1` 指容器自身；远程连接应按[部署指南](docs/deploy.md)配置 TLS |
| Nacos 配置缺失或应用启动失败 | 用 `scripts/nacos_config.py check` 核对命名空间 ID、分组及两个导入文件；控制台端口和 SDK 端口不能混用，见 [Nacos 排查](docs/nacos.md#生效规则与验收) |
| Liquibase 拒绝安装到非空库 | 首装需要单独的空库。先核对 `CORE_DB_URL`，不要直接删除已有数据或 Liquibase 记录来绕过检查 |
| 首次启动提示 `Set CORE_ADMIN_PASSWORD`，或重启后新密码无效 | 初始化只在没有用户记录时创建 `admin`。首次提供符合长度的密码；已有环境改密走后台，不用首次安装变量替代 |
| Windows 报 `Unable to establish loopback connection` | 若堆栈包含 `UnixDomainSockets.connect0`，按[本地启动](docs/local-start.md#2-后端)临时指定不存在的短路径作为 `jdk.net.unixdomain.tmpdir`，不改全局配置 |
| 登录页打不开、API 返回 HTML、前端出现 `502` | 先直连后端验证就绪及登录配置。开发检查 `VITE_API_PROXY_URL`；线上确认 `/management`、`/common`、`/messaging` 转发到单体或网关，不要让 API 落进 SPA 路由回退 |
| 能登录但页面或接口访问失败 | `401` 先检查会话、各服务的签名密钥和 Redis 是否一致；`403` 再查角色、菜单接口关联、请求方法及完整路径。在微服务模式不要通过直连下游绕开网关 |
| 已开租户但没有企业编码，或登录提示输入企业编码 | 用 `GET /management/user/login` 的 `tenantEnabled` 核对实际入口。确保前端连接的是预期环境，各服务的租户配置一致 |
| 上传后无法下载，或 OSS 提示不支持后端上传 | 本地存储检查写入和读取使用同一持久化目录；OSS 确认走「获取直传策略 → 浏览器上传 → 文件登记」，并核对存储权限和 CORS |

## 验证与发布

| 目标 | 命令或入口 |
| --- | --- |
| 后端构建及测试 | 在 `miosen` 运行 `mvn verify`。仅验证单体依赖与产物，可用 `mvn -pl standalone -am verify` |
| 前端单测及构建 | 在 `miosen-vue` 运行 `npm ci`、`npm run test:unit`、`npm run build`；构建包含类型检查，产物是 `dist/` |
| 真浏览器验收 | 用独立库运行后端和站点，在前端安装 Chromium 后执行 `npm run test:e2e`。逐页验证授权导航和主要查询，另验注册、权限、头像回显、真实改密、分片上传、通知维护及配置凭据不入审计。[启动指南](docs/local-start.md#3-前端与验收)列明环境变量；用例写入测试数据，不对生产库运行 |
| 后端 PR 检查 | [`Verify backend`](.github/workflows/verify.yml) 验证静态／Nacos、单体／微服务、租户启用／关闭共八组，再单独验证容器后端快速启动 |
| 双仓发行 | [`Verify paired release`](.github/workflows/smoke.yml) 固定配套提交，运行原生四组和容器两组浏览器验收。私有仓先配置[只读跨仓访问](docs/release-checklist.md#固定提交的联合验收)，公开后无需专用凭据 |

生产环境由 Nginx 托管前端 `dist/`，通过 HTTPS 同源反代 API；不要发布 Vite 开发服务器或暴露下游、数据库和 Redis 端口。升级前备份数据库、上传文件和密钥，先在隔离环境验证迁移及登录。

| 指南 | 说明 |
| --- | --- |
| [本地启动](docs/local-start.md) · [部署与升级](docs/deploy.md) | 原生调试、Nginx HTTPS、备份和迁移 |
| [配置索引](docs/configuration.md) · [Nacos 与基础配置](docs/nacos.md) | 配置来源、变量、模板、导入及故障排查 |
| [动态菜单与接口授权](docs/dynamic-menu-api.md) · [接口版本与修订](docs/api-versioning.md) · [二次开发](docs/extending-core.md) · [拆分边界](docs/release-boundary.md) | API 登记、定义差异与兼容性检查、页面／按钮绑定、授权验收与数据归属 |
| [开源后台对标](docs/framework-comparison.md) | 同类框架可借鉴的能力、Miosen 已有实现与 Core 边界 |
| [文件与通知接入](docs/files-and-notifications.md) | 本地／OSS 上传选择、存储清理、通知配置到收件及可复用联调脚本 |
| [版本策略](docs/versioning.md) · [发布检查](docs/release-checklist.md) · [变更记录](CHANGELOG.md) | 如何选主／次／修订版本、以 Squash 后的前后端提交配对验收、发布和回补 |
| [贡献指南](CONTRIBUTING.md) · [仓库维护](docs/repository-maintenance.md) | 分支、PR、必需检查和主分支保护 |
| [安全问题报告](SECURITY.md) | 私密报告安全问题，不在 Issue 或群聊公开凭据与用户信息 |

## 招募开源共建伙伴

我们欢迎愿意一起维护 Miosen 的开发者。后端可以从认证与权限的回归测试、Liquibase 迁移、部署脚本和可选集成入手；也欢迎完善文档、复现问题或帮助评审 PR。

第一次参与可以先按[贡献指南](CONTRIBUTING.md)在空库跑通项目，再到 [Issues](https://github.com/Mint-Blue-Lemon/miosen/issues) 讨论想认领的问题。提交 PR 时说明改动、复现步骤和验证结果；涉及接口或菜单的改动请同时核对配套前端。

[点击加入 QQ 群「miosen流程群」](https://qm.qq.com/q/nWTZdotTgc)，也可以扫码加入。群聊用于交流和认领任务，缺陷及改动决策以 GitHub Issue 或 PR 为准。

<img src="docs/assets/miosen-qq-group.jpg" width="280" alt="QQ 群 miosen流程群入群二维码">

## 许可与署名

项目源码按 [Apache License 2.0](LICENSE) 发布。版权及维护者署名见 [NOTICE](NOTICE)；已有作者和第三方声明予以保留。第三方依赖按[各自许可](THIRD_PARTY.md)使用，项目许可不授予商标使用权。
