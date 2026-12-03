# 安全问题报告

请通过 GitHub [私密报告后端漏洞](https://github.com/Mint-Blue-Lemon/miosen/security/advisories/new)，也可在仓库 **Security → Advisories → Report a vulnerability** 进入。提供受影响版本或提交 SHA、组件、影响范围和使用测试数据的最小复现。不在公开 Issue、PR、群聊中发送可用凭据、用户数据或未修复的细节。

若登录后仍看不到入口，请联系维护者索取私密渠道，仅说明需要报告安全问题，不公开细节。没有收到安全更新的旧版应尽快升级至维护者发布的修复版本；当前没有单独的长期支持分支。

部署时使用独立的数据库、Redis 与密钥，只通过 HTTPS 反代暴露站点和入口 API，默认不开放自助注册。详见[部署指南](docs/deploy.md)。
