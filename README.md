# Miosen

Miosen 是基于 Spring Boot 的后台管理基础框架，由**广州森见未来数字科技有限公司**发起并维护。它为企业内部管理系统和多租户应用提供统一认证、组织权限、动态菜单和接口授权、字典、系统配置、文件及通知。默认推荐一个 Java 进程的单体模式，也可用 Spring Cloud 分开部署。

| 仓库 | 内容 |
| --- | --- |
| **`miosen`**（本仓库） | Java 后端、单体启动器、网关和空库初始化 |
| [`miosen-vue`](https://github.com/Mint-Blue-Lemon/miosen-vue) | 配套的 Vue 3 管理前端 |

这里仅发布基础框架，不包含 AI 研发、项目沙盒、订单支付等原产品业务，也不包含原产品的账号、配置或数据。

## 框架能力

| 模块 | 职责 |
| --- | --- |
| `standalone` | 将认证、系统管理和消息装入一个 Spring Boot 应用；进程内调用，不启动网关或注册中心 |
| `Gateway` | 微服务模式的统一入口、动态接口访问策略 |
| `auth` | 登录会话、验证码、文件和可选第三方认证 |
| `system` | 组织、角色、用户、菜单、权限和系统配置 |
| `Messaging` | 站内通知和可选外部消息渠道 |
| `framework`、`Entity` | 公共框架和数据模型 |
| `db-migration` | 独立空库初始化，不导入业务记录或默认用户 |

## 快速启动：单体

准备 **JDK 21、Maven 3.9、MySQL 8.4 和 Redis**。前端需要 **Node.js 22.18+（22.x）或 24.11+**。按照[本地启动](docs/local-start.md)建立独立空库和 Redis 逻辑库，配置数据库密码、JWT 密钥和首次安装密码。不要接入原产品库。

在后端仓库根目录运行：

```sh
mvn -pl standalone -am verify
java -jar standalone/target/standalone-1.0-SNAPSHOT.jar
```

`http://127.0.0.1:18091/actuator/health/readiness` 返回 `UP` 后，在 `miosen-vue` 仓库运行 `npm ci`、`npm run dev`，打开 `http://127.0.0.1:5186/login`。首个管理员为 `admin`，密码由 `CORE_ADMIN_PASSWORD` 设置，初始化完成后可移除该变量。既有管理员的密码不会因重启被重置。

单体后端仅启动一个 Java 进程，默认仍需 MySQL 和 Redis，无需 Gateway、Nacos 或 Kubernetes。默认以单组织模式运行；在新环境设置 `CORE_TENANCY_ENABLED=true` 可启用租户隔离，平台企业编码为 `PLATFORM`。短信、邮件、OSS 及第三方登录需要单独配置。

### 切换为微服务

在后端执行 `mvn verify`，按[微服务启动顺序](docs/local-start.md#微服务)启动 `system`、`auth`、`Messaging` 和 `Gateway`。默认使用静态发现。两种模式保留相同的 API 前缀和权限归属，前端无需重新构建。切换前停止原拓扑；不要让两套拓扑共用同一个运行中的环境。

## 验证与部署

- [部署与升级](docs/deploy.md)：单体与微服务、Nginx 同源反代、备份与迁移。
- [扩展指南](docs/extending-core.md)：新增菜单、接口和租户数据。
- [数据与发布边界](docs/release-boundary.md)：哪些源码和数据属于基础版。
- [发布检查](docs/release-checklist.md)：前后端版本配对、两种拓扑的空库验收及公开条件。
- [贡献与仓库维护](CONTRIBUTING.md)：分支、PR、必需检查和主分支保护。
- [安全问题报告](SECURITY.md)：安全问题请走私密报告，不要放到公开 Issue 或群聊中。

## 招募开源共建伙伴

我们欢迎愿意一起维护 Miosen 的开发者。后端可以从认证与权限的回归测试、Liquibase 迁移、部署脚本和可选集成入手；也欢迎完善文档、复现问题或帮助评审 PR。

第一次参与可以先按[贡献指南](CONTRIBUTING.md)在空库跑通项目，再到 [Issues](https://github.com/Mint-Blue-Lemon/miosen/issues) 讨论想认领的问题。提交 PR 时说明改动、复现步骤和验证结果；涉及接口或菜单的改动请同时核对配套前端。

[点击加入 QQ 群「miosen流程群」](https://qm.qq.com/q/nWTZdotTgc)，也可以扫码加入。群聊用于交流和认领任务，缺陷及改动决策以 GitHub Issue 或 PR 为准。

<img src="docs/assets/miosen-qq-group.jpg" width="280" alt="QQ 群 miosen流程群入群二维码">

## 许可与署名

项目源码按 [Apache License 2.0](LICENSE) 发布。版权及维护者署名见 [NOTICE](NOTICE)；已有作者和第三方声明予以保留。第三方依赖按[各自许可](THIRD_PARTY.md)使用，项目许可不授予商标使用权。
