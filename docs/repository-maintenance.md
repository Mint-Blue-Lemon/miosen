# 仓库维护

`miosen` 与 `miosen-vue` 仅允许 Squash 合并，并在合并后自动删除源分支。保持 `main` 为默认分支；日常推送放在功能、修复或文档分支。版本发布记录后端和前端的完整提交 SHA。

## 主分支规则

在 GitHub **Settings → Rules → Rulesets** 创建分支规则集，将目标设为默认分支、状态设为 Active。若使用 **Settings → Branches** 下的经典保护，目标填写 `main`，不要对同一分支重复叠加两套规则。

| 规则 | 推荐设置 |
| --- | --- |
| 变更入口 | 要求 PR；禁止普通直推、强推和删除；规则适用于管理员，不配置常驻绕过名单 |
| 评审 | 要求解决评审对话；有独立维护者后要求至少一人批准，并在新增提交后重新审核 |
| 后端必需检查 | `Backend build and smoke (standalone, tenant false)`、`Backend build and smoke (standalone, tenant true)`、`Backend build and smoke (gateway, tenant false)`、`Backend build and smoke (gateway, tenant true)` |
| 容器必需检查 | 后端 `Container quickstart backend`，前端 `Frontend container` |
| 前端必需检查 | `Frontend build` |

Nacos 接入增加四个检查：`Nacos build and smoke (standalone, tenant false)`、`Nacos build and smoke (standalone, tenant true)`、`Nacos build and smoke (gateway, tenant false)`、`Nacos build and smoke (gateway, tenant true)`。首次运行通过后也加入后端必需检查；默认静态拓扑的四个检查名保留。

先让每个检查至少在 PR 上成功运行一次，然后在各自仓库选择对应检查，来源限定为 GitHub Actions。如果已经使用过旧的 `Backend build and standalone smoke` 检查名，迁移规则时将其替换为上表检查，否则 PR 会一直等待不再产生的状态。不要把手动触发的 `Verify paired release` 设为每个 PR 的必需检查；它是发布门槛。启用后验证来自功能分支的 PR 可以按规则合并，并用 GitHub 界面或 API 确认 `main` 受保护。

## 私有预检限制

当前 GitHub 套餐下，两个私有框架仓库的分支保护和规则集均不可启用。合并方式不会阻止 Git 直推；在保护实际启用前，PR 流程是维护约定，推送权限只授予需要的维护者。仓库不自动公开或升级；维护者手动公开框架仓，或保留私有并升级到支持保护的套餐后，再启用上述规则。原产品仓库不在此变更范围。

分支规则保护特定分支。若另需对所有分支限制推送文件路径、扩展名或大小，要单独评估 GitHub Push Ruleset 的套餐支持；它不是必需 PR 或分支保护的替代品，也不能替代凭据扫描。

## 对外维护

- 「About」填写框架定位、技术标签及配套仓库地址，避免把原产品生产站点作为演示环境。Issue 和 PR 使用随仓模板，安全问题走私密报告。
- 在 GitHub **Settings → Code security** 中启用私密漏洞报告，并用非维护者身份确认 **Security → Advisories → Report a vulnerability** 可以打开。入口不支持时，由维护者公布可用的私密渠道。
- 公开后允许外部贡献者通过 Fork 提交 PR；保留首次外部工作流的审批和受限的 `GITHUB_TOKEN` 权限。不要为了让测试跑通给 Fork 发送仓库 Secret。固定配对工作流由维护者按需运行。
- 合并依赖更新前查看变更及 CI：后端 Maven、前端 npm、GitHub Actions 由 Dependabot 提醒；容器基础镜像随应用验收更新，不只修改版本号后直接发布。
