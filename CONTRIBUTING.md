# 贡献指南

先读 [README](README.md)、[本地启动](docs/local-start.md)和[扩展指南](docs/extending-core.md)。这是独立框架，不接入原产品的配置、数据和构建历史。

- 缺陷报告请附版本、影响模块、脱敏日志和最小复现；安全问题走[私密报告](SECURITY.md)。
- 修改前后端公共行为时补回归测试；修改菜单、角色或接口时同时验证未授权路径；数据库变更追加 Liquibase changeset。
- 在仓库根目录执行 `mvn verify`。涉及前后端接口契约时，同时在 `miosen-vue` 运行前端验证，并用独立测试库执行[联合验收](docs/release-checklist.md)。
- 不提交凭据、数据库导出、现场账号、上传数据或构建产物。新增依赖和媒体资产请说明出处与许可。
