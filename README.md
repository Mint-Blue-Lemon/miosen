# Miosen

Miosen 是基于 Spring Boot 和 Spring Cloud 的后台管理基础框架，由**广州森见未来数字科技有限公司**发起并维护。它提供登录、组织、权限、系统配置等基础能力，适合作为企业内部管理系统或多租户应用的起点。

| 仓库 | 内容 |
| --- | --- |
| **`miosen`**（本仓库） | Java 后端、网关和空库初始化 |
| [`miosen-vue`](https://github.com/Mint-Blue-Lemon/miosen-vue) | 配套的 Vue 3 管理前端 |

这里仅发布基础框架，不包含 AI 研发、项目沙盒、订单支付等原产品业务，也不包含原产品的账号、配置或数据。

## 框架能力

| 模块 | 职责 |
| --- | --- |
| `Gateway` | 管理端统一入口、动态接口访问策略 |
| `auth` | 登录会话、验证码、文件和可选第三方认证 |
| `system` | 组织、角色、用户、菜单、权限和系统配置 |
| `Messaging` | 站内通知和可选外部消息渠道 |
| `framework`、`Entity` | 公共框架和数据模型 |
| `db-migration` | 独立空库初始化，不导入业务记录或默认用户 |

## 快速启动

准备 **JDK 21、Maven 3.9、MySQL 8 和 Redis**。默认使用静态服务发现，不要求 Nacos 或 Kubernetes。

1. 按[本地启动](docs/local-start.md)创建独立空库，配置数据库、Redis、部署密钥和首次安装密码。不要连接原产品库。
2. 在本仓库根目录运行 `mvn verify`。依次启动 `system`、`auth`、`Messaging` 和 `Gateway`，每一步等待相应服务就绪。
3. 在配套前端运行 `npm ci`、`npm run dev`，打开 `http://127.0.0.1:5186/login`。首个管理员为 `admin`，密码由部署者设置；启用租户时平台企业编码为 `PLATFORM`。

默认以单组织模式启动，使用 `CORE_TENANCY_ENABLED` 可在新环境开启租户隔离。空库迁移与管理员初始化由 `system` 执行，初始化后可移除 `CORE_ADMIN_PASSWORD`，重启不会重置密码。邮件、短信、OSS 和第三方登录是可选集成，需要部署者自行配置。

## 验证与部署

- [部署与升级](docs/deploy.md)：Nginx 同源反代、备份与迁移。
- [扩展指南](docs/extending-core.md)：新增菜单、接口和租户数据。
- [数据与发布边界](docs/release-boundary.md)：哪些源码和数据属于基础版。
- [发布检查](docs/release-checklist.md)：前后端版本配对、联合验收及公开条件。
- [安全问题报告](SECURITY.md)：安全问题请走私密报告，不要放到公开 Issue 或群聊中。

## 招募开源共建伙伴

我们欢迎愿意一起维护 Miosen 的开发者。后端可以从认证与权限的回归测试、Liquibase 迁移、部署脚本和可选集成入手；也欢迎完善文档、复现问题或帮助评审 PR。

第一次参与可以先按[贡献指南](CONTRIBUTING.md)在空库跑通项目，再到 [Issues](https://github.com/Mint-Blue-Lemon/miosen/issues) 讨论想认领的问题。提交 PR 时说明改动、复现步骤和验证结果；涉及接口或菜单的改动请同时核对配套前端。

[点击加入 QQ 群「miosen流程群」](https://qm.qq.com/q/nWTZdotTgc)，也可以扫码加入。群聊用于交流和认领任务，缺陷及改动决策以 GitHub Issue 或 PR 为准。

<img src="docs/assets/miosen-qq-group.jpg" width="280" alt="QQ 群 miosen流程群入群二维码">

## 许可与署名

项目源码按 [Apache License 2.0](LICENSE) 发布。版权及维护者署名见 [NOTICE](NOTICE)；已有作者和第三方声明予以保留。第三方依赖按[各自许可](THIRD_PARTY.md)使用，项目许可不授予商标使用权。
