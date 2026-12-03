# 仓库维护

`miosen` 与 `miosen-vue` 仅允许 Squash 合并，并在合并后自动删除源分支。保持 `main` 为默认分支；日常推送放在功能、修复或文档分支。版本发布记录后端和前端的完整提交 SHA。

## 主分支规则

`main` 只能由 GitHub 合并 PR 更新，维护者和自动化账号都不例外。每个仓库自带一份 `.github/rulesets/main.json`：[后端规则](../.github/rulesets/main.json)。前端使用 `miosen-vue` 仓内的同名文件，两个文件的必需检查不同。**提交 JSON 不会启用远端保护。**

1. 确认目标仓库的 PR 已产生下方检查。在 **Settings → Rules → Rulesets → New ruleset → Import a ruleset** 选择本仓 JSON，确认目标为 `refs/heads/main`、状态 **Active**、绕过名单为空，保存。已有同名规则时编辑现有规则，不叠加。不要选择锁定分支或限制所有更新，那样正常合并也会被阻断。
2. 打开仓库的 **Branches → main** 和规则集详情。用 GitHub CLI 也可只读复核（在对应仓库运行）：`gh api 'repos/{owner}/{repo}/branches/main' --jq .protected` 应为 `true`；`gh api 'repos/{owner}/{repo}/rules/branches/main' --jq '.[].type'` 应至少包含 `pull_request`、`required_status_checks`、`non_fast_forward`、`deletion`。在规则集详情复核批准数、检查来源和空绕过名单；仅看 `protected` 不够。
3. 在下一份正常 PR 的合并区确认必需检查和未解决的评审对话会阻止合并；不通过向 `main` 直推来测试。以后改 CI 作业名，先让新名在 PR 上产生结果，再切换必需检查、移除旧名。

| 规则 | 推荐设置 |
| --- | --- |
| 变更入口 | 要求 PR；禁止普通直推、强推和删除；规则适用于管理员，不配置常驻绕过名单 |
| 评审 | 要求解决评审对话；单维护者阶段必需批准为 0（仍必须开 PR）。有独立维护者后调为 1 并使旧批准在新提交后失效 |
| 后端必需检查 | `Backend build and smoke (standalone, tenant false)`、`Backend build and smoke (standalone, tenant true)`、`Backend build and smoke (gateway, tenant false)`、`Backend build and smoke (gateway, tenant true)` |
| 容器必需检查 | 后端 `Container quickstart backend`，前端 `Frontend container` |
| 前端必需检查 | `Frontend build` |

后端规则还包含四个必需的 Nacos 检查：`Nacos build and smoke (standalone, tenant false)`、`Nacos build and smoke (standalone, tenant true)`、`Nacos build and smoke (gateway, tenant false)`、`Nacos build and smoke (gateway, tenant true)`。共后端 9 项、前端 2 项，来源限定 GitHub Actions，并要求 PR 分支跟上目标分支。

旧的 `Backend build and standalone smoke` 已不再产生，迁移规则时不能保留。手动触发的 `Verify paired release` 是发布门槛，不是每份 PR 的必需检查。GitHub 的[套餐范围](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/about-rulesets)和[导入说明](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/managing-rulesets-for-a-repository#importing-a-ruleset)可用于复核操作。

## 当前生效状态

2026-12-03，两仓已公开并验证可匿名克隆。GitHub 对两个 `main` 都返回 `protected=true`；[后端生效规则](https://github.com/Mint-Blue-Lemon/miosen/rules/28632253)要求 9 项检查，[前端生效规则](https://github.com/Mint-Blue-Lemon/miosen-vue/rules/28632346)要求 2 项。两条规则均为 Active、无绕过名单，包括管理员在内都须通过 PR。公开源码不会自动合并候选 PR、创建版本标签或发布 Release。

本地误推另有[防护钩子](../.githooks/pre-push)。在没有自定义 `core.hooksPath` 且没有现有 `pre-push` 的克隆，可用 Git Bash 在仓库根目录安装：

```sh
dst=$(git rev-parse --git-path hooks/pre-push)
if [ -z "$(git config --get core.hooksPath)" ] && [ ! -e "$dst" ]; then
  install -m 755 .githooks/pre-push "$dst"
fi
```

已有钩子则手动整合，不覆盖。钩子检查**远端目标**，即使从其他本地分支向 `main` 推送或删除 `main` 也会拒绝；不限制功能分支或版本标签。它只作用于安装过的克隆，不能约束网页、API 或其他客户端，也不能代替 GitHub 的保护。分支与发版的日常操作见[版本策略](versioning.md)。

分支规则保护特定分支。若另需对所有分支限制推送文件路径、扩展名或大小，要单独评估 GitHub Push Ruleset 的套餐支持；它不是必需 PR 或分支保护的替代品，也不能替代凭据扫描。

## 对外维护

- 「About」填写框架定位、技术标签及配套仓库地址，避免把原产品生产站点作为演示环境。Issue 和 PR 使用随仓模板，安全问题走私密报告。
- 在 GitHub **Settings → Code security** 中启用私密漏洞报告，并用非维护者身份确认 **Security → Advisories → Report a vulnerability** 可以打开。入口不支持时，由维护者公布可用的私密渠道。
- 公开后允许外部贡献者通过 Fork 提交 PR；保留首次外部工作流的审批和受限的 `GITHUB_TOKEN` 权限。不要为了让测试跑通给 Fork 发送仓库 Secret。固定配对工作流由维护者按需运行。
- 合并依赖更新前查看变更及 CI：后端 Maven、前端 npm、GitHub Actions 由 Dependabot 提醒；容器基础镜像随应用验收更新，不只修改版本号后直接发布。
