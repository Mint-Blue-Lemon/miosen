# 贡献指南

先读 [README](README.md)、[本地启动](docs/local-start.md)和[扩展指南](docs/extending-core.md)。这是独立框架，不接入原产品的配置、数据和构建历史。

- 缺陷报告请附版本、影响模块、脱敏日志和最小复现；安全问题走[私密报告](SECURITY.md)。
- 修改前后端公共行为时补回归测试；修改菜单、角色或接口时同时验证未授权路径；数据库变更追加 Liquibase changeset。
- 在仓库根目录执行 `mvn verify`。改动 Nacos 模板或导入工具时，另跑 `python -m unittest discover -s scripts/tests -v`。涉及前后端接口契约时，同时在 `miosen-vue` 运行前端验证，并用独立测试库执行[联合验收](docs/release-checklist.md)。
- 不提交凭据、数据库导出、现场账号、上传数据或构建产物。新增依赖和媒体资产请说明出处与许可。

## 分支与合并

从 `main` 创建 `feat/<主题>`、`fix/<主题>` 或 `docs/<主题>` 分支，推送后开 PR。涉及接口、权限种子或部署改动时说明单体与微服务的验证结果；前后端一起变更时关联两边 PR。`main` 只通过 PR Squash 合并，不直接推送、强推或删除主分支。

外部贡献者先 Fork，向本仓库的 `main` 提交 PR。普通 PR 检查使用独立测试配置，不需要仓库密钥、第三方供应商账号或生产访问。提交新增依赖、代码和资产前，请确保有权按适用许可分发，并保留原作者及第三方声明。

[仓库维护规则](docs/repository-maintenance.md)列出已生效的主分支保护、必需检查及本机防误推钩子。钩子可选；未安装也不能绕过 GitHub 的 PR 要求。用户可见的变化写进 [CHANGELOG 的「未发布」](CHANGELOG.md)。如何选择修订／次／主版本、合并后对齐前端和发布紧急修复，见[版本策略](docs/versioning.md)。
