# 接口版本、统一授权与同步

同一服务、HTTP 方法及完整路径是一条逻辑接口。接口列表和菜单选择只显示一次，绑定一次即可作用于该接口的全部运行版本。版本由开发者及部署配置维护，管理员不需要复制菜单或逐版本配置角色。

## 数据与编号

| 内容 | 存储与作用 |
| --- | --- |
| 逻辑接口 | `sys_api`，服务、方法、路径唯一；保留已有 ID、启停状态、访问策略和菜单绑定 |
| 运行定义 | `sys_api_version`，逻辑接口 ID 与实际业务版本唯一；分别保存结构、修订和移除状态 |
| 修订历史 | `sys_api_revision`，每条历史带业务版本；同一逻辑接口的修订号连续，差异只比较相同业务版本 |
| 同步状态 | `sys_api_sync_state`，按所属服务和业务版本分别记录已接受发布、批次及最近失败 |
| `BaseEntity.version` | 表单及数据库写入的乐观锁，和业务版本、定义修订无关 |

例如 `system / GET /management/users` 同时提供 1.0、2.0，管理端仍只有一条接口，角色也只绑定原有菜单。权限查询先确认所请求版本确实存在，再使用逻辑接口的统一策略和菜单，不会因另一个版本公开而接受不存在的版本。

接口页的「可用版本」表示代码目录中尚未移除的定义，不等于实时在线实例数。在线与健康状态以 Nacos 为准。「当前定义」可切换版本查看结构，菜单授权始终只有一份；如果两代接口需要不同的业务权限，请使用不同逻辑路径。

## 原生路由

本项目使用 Framework 7 的 `version` 映射与 Spring Cloud LoadBalancer 5.0.5 的原生 API 版本 supplier。Nacos 维护实例及元数据，版本筛选保留 Nacos 的负载均衡算法；Nacos 模式关闭 LoadBalancer 的第二层缓存。

```java
@GetMapping(path = "/users", version = "1.0")
public UserV1 usersV1() { /* ... */ }

@GetMapping(path = "/users", version = "2.0")
public UserV2 usersV2() { /* ... */ }
```

| 配置 | 默认与含义 |
| --- | --- |
| `CORE_API_VERSION_HEADER` | `X-API-Version`，MVC、网关、Feign 和权限匹配统一使用 |
| `CORE_API_DEFAULT_VERSION` | `1.0.0`，旧客户端不传版本时的稳定默认，不随新发布自动递增 |
| `CORE_API_VERSION` | `1.0.0`，当前实例支持并登记的 API 业务版本 |
| `CORE_API_SUPPORTED_VERSIONS` | 不填时只提供实例版本；单体可设 `1.0,2.0`，支持多个处理器版本 |
| 静态实例 `metadata[API_VERSION]` | 目标实例的单个业务版本；默认静态地址可通过 `CORE_SYSTEM_API_VERSION` 等覆盖 |
| Nacos `metadata[API_VERSION]` | 自动引用 `miosen.api-version.instance-version`，一个实例只登记一个值 |

`1`、`1.0`、`v1` 在请求及目录中规范化为 `1.0.0`。Gateway 补充缺省头并拒绝重复或逗号列表；下游 Servlet 鉴权也验证请求头。`1.0+` 仅用于 Spring 处理器的基线声明，不能当作请求值或实例元数据。Spring 会先选最高匹配声明，再严格校验固定版本；不能把较低基线当作固定版本失配后的兜底。

Gateway 与 Feign 都通过 `spring.cloud.loadbalancer.configurations=api-version` 筛选实例，`fallback-to-available-instances=false`。无匹配实例时返回不可用，不向其他版本回退。未登记的请求版本会先被动态策略拒绝，不保证一定由负载均衡层返回 503。

Nacos 单实例多版本元数据不受原生相等匹配支持，因此本项目拒绝 Nacos 实例配置多个支持版本；需要分别部署。例如同时启动业务 API 1.0 与 2.0 的两个 `system` 实例，各自设置对应的 `CORE_API_VERSION`。默认版本仍保持 1.0，调用方升级后显式发送 2.0。

Feign 默认使用**目标服务**的业务版本约定，不复制外部入站请求的版本。某个目标尚未升级时仍可使用稳定版本：

```yaml
spring:
  cloud:
    loadbalancer:
      clients:
        auth:
          api-version:
            default: "1.0.0"
```

确需调用新版本的 Feign 方法可以声明 `X-API-Version` 请求头；客户端默认与显式值均会规范化。目标端的 `version` 映射、实例元数据和调用约定必须一致，不能假定所有服务一起升级。

## 同步和统一权限

启动或管理员点击「同步接口」时扫描。单体扫描全部已加载模块，微服务只扫描当前进程；管理端按钮不远程扫描其他服务。

先完成处理器选择、契约解析及歧义检查，再取得服务级分布式锁。不同业务版本共用服务锁，因为它们会维护同一逻辑接口和连续修订号；同步状态、批次验证及移除判断仍按业务版本独立。每个服务版本的写入使用同一数据库事务，失败整体回滚。

新版本沿用逻辑接口的 ID、手动权限、启停状态和菜单关系，不生成另一份菜单绑定。代码显式访问策略用于新逻辑接口的首次登记；已有接口的访问策略仍由管理端维护，不能依靠发布新版本重置管理员设置。接口在某个版本移除，只关闭该版本的运行定义；全部已登记版本都移除时才停用逻辑接口。整体移除后重新出现仍保留停用状态，管理员核对后恢复。

重复同步相同定义不增加修订。同一路由仅用任意 header、params、consumes 等区别多个处理器，且版本不能唯一确定处理器时，仍拒绝登记，避免授权含糊。扫描为空不自动清空目录，完全没扫到的服务也不等于已经退役。

Redis 策略字段含业务版本，以避免把不存在或已移除版本误认为可调用；策略值来自唯一逻辑接口。全量缓存刷新使用独立分布式锁，避免不同服务同时刷新写回旧快照。网关的策略快照仍按现有周期刷新，最终权限与菜单检查继续由下游执行。

同步失败、等待锁超时或缓存刷新失败会使单体和微服务启动失败，不能只记日志后继续就绪。单体内各服务版本独立提交，部分失败不会撤销之前已成功的范围，可在同步状态查看具体失败。

## 定义和变更

使用 Swagger Core Jakarta 生成 OpenAPI 3 定义，使用 OpenAPITools `openapi-diff-core` 比较兼容性。结构包含声明参数、请求体、常见文件字段、响应泛型及可解析校验约束；版本映射条件保存在 `x-spring-api-version`。

| 变更 | 含义 |
| --- | --- |
| 初始基线／新增定义 | 首次建立当前运行版本的结构记录 |
| 说明变更 | 名称、模块或弃用信息变化 |
| 结构变更 | 比较器未发现不兼容项，仍需实际业务测试 |
| 不兼容变更 | 例如新增必填参数、删除承诺必返的响应字段 |
| 待核对 | 比较失败、路由条件变化或需确认的响应属性删除 |
| 移除／重新出现 | 当前业务版本的接口生命周期变化 |
| 版本移除 | 列表的汇总状态；有某个版本移除，但其他版本仍可使用，不停用整条逻辑接口 |

实现内部变化由 Git 和发布记录追踪，权限修改使用操作审计，不混入定义兼容性。历史每页默认 10 条、最多 50 条，不在列表里返回大快照。当前定义返回普通 JSON 数据，兼容 Boot 4 默认 Jackson 3。

反射无法完整推断 `Object`、动态 Map、原始 `Result`、运行时校验分组、自定义序列化、状态码分支和业务语义。复杂接口需要专门契约与业务测试；自动比较通过不代表调用方一定兼容。

## 发布与回滚

```text
CORE_API_VERSION=2.0.0
CORE_APP_VERSION=1.10.0
CORE_API_RELEASE_ID=commit-or-artifact-label
CORE_API_GENERATION=42
```

业务版本、应用版本、部署批次各自独立。正式部署按每个服务和业务版本分配递增正整数批次；同批次副本必须是同一制品和定义。较低批次不能覆盖较高批次。回滚旧代码也使用更高批次，例如 43。不同业务版本不互相覆盖已接受批次。

批次 0 仅适合本地体验。同标签可重复同步；没有正整数批次且发布标签变化时，仅对合法语义标签比较，无法比较的提交哈希拒绝覆盖。不要在生产依赖默认标签判断制品新旧。

配置在启动时读取。Nacos 发布号及业务版本应随各实例的实际制品提供，不能用共享、随时变动的配置假定所有服务版本相同。对于同一 API 版本下的兼容修复可滚动部署；同一版本内新增了旧副本没有的路径时，仍需完成部署再开放入口，或使用新 API 版本。接口版本不解决不兼容数据库迁移，字段删除和重命名仍需先做兼容迁移。

Nacos 可能在 ApplicationRunner 执行前注册实例。启动失败会退出，但不构成零窗口发布准入；应配合注册、下线和流量切换流程。Kubernetes readiness 也不会自动约束通过 Nacos 发现的流量。本功能没有实现完整灰度发布平台。

## 迁移与契约检查

先由单体或 system 执行迁移，再升级其他服务。`core-007-api-routing-versions` 保留逻辑接口唯一约束和全部菜单 ID，规范化旧版本，复制现有定义到 `sys_api_version`，给历史和同步状态补版本。遇到非语义版本时中止，安装者核对后再升级，不能强制转换不明数据。

四张接口治理表均为平台全局能力，不加入租户隔离表清单。权限表单只写逻辑接口的策略与启停，必须携带乐观锁版本，过期返回 409。

`standalone/ApiContractBaselineTest` 离线扫描实际 Controller，不创建业务 Bean 或连接基础设施。未声明版本的基线键保持 `METHOD path`，显式声明版本附加 `@版本`，支持同路径多个声明；检查删除、不兼容和需评审的结构变化。

```sh
mvn verify
# 评审兼容性后才能更新基线，不用它绕过调用方适配：
mvn -pl standalone -am -Dtest=ApiContractBaselineTest -Dsurefire.failIfNoSpecifiedTests=false -Dcore.api.contract.update=true test
```

PowerShell 将每个 `-D...` 参数整体放在单引号中。升级前备份并按双仓固定提交验收，不回改已经执行的迁移。

## 能力依据

- [Spring Framework 7 版本映射](https://docs.spring.io/spring-framework/reference/7.0/web/webmvc-versioning.html)
- [Spring Cloud 原生 API 版本负载均衡](https://docs.spring.io/spring-cloud-commons/reference/5.0/spring-cloud-commons/loadbalancer.html#api-version-based-load-balancing)
- [LoadBalancer 5.0.5 实例筛选实现](https://github.com/spring-cloud/spring-cloud-commons/blob/v5.0.5/spring-cloud-loadbalancer/src/main/java/org/springframework/cloud/loadbalancer/core/ReactiveApiVersionServiceInstanceListSupplier.java)
- [Alibaba Nacos 负载均衡装配](https://github.com/alibaba/spring-cloud-alibaba/blob/2025.1.0.0/spring-cloud-alibaba-starters/spring-cloud-starter-alibaba-nacos-discovery/src/main/java/com/alibaba/cloud/nacos/loadbalancer/NacosLoadBalancerClientConfiguration.java)

## 本轮验收

2026-12-07，在隔离数据库及 Redis 中验证，未连接商业库或现网。

| 范围 | 结果 |
| --- | --- |
| 后端回归与离线契约 | 205 项执行成功，0 失败、0 跳过；短信验证码的 3 项 Redis 集成测试使用独立 Redis 执行，外部短信供应商使用受控替身 |
| 前端回归与构建 | 80 项单元测试通过，类型检查和生产构建通过 |
| 旧库升级 | 从 `core-006` 升至 `core-007`，规范化旧 `v1`，原接口 ID、菜单绑定行 ID 和关联关系保留 |
| 双版本并存 | 真实 Gateway 连接 1.0、2.0 两个单体实例；缺省请求只到 1.0，显式请求到 2.0，不存在版本不回退，歧义请求头返回 400 |
| Nacos 双版本 | 开启鉴权的真实单节点 Nacos 3.1.1 注册两个 system 实例；缺省到 1.0、显式到 2.0，2.0 system 经 Feign 调用仅有 1.0 的 auth 完成登录；同一路由仍仅一条逻辑接口，未知及下线版本不回退 |
| 统一目录与授权 | 两版只有一条逻辑接口，运行定义指向原 ID，两份定义返回相同菜单；移除 2.0 定义不影响 1.0 和逻辑接口启用状态 |
| 故障回滚 | 向隔离库注入版本定义更新故障，确认修订写入回滚、对应同步范围记录失败，移除故障后可重试 |
| 浏览器 | 10 项 Playwright 专项通过，覆盖管理员真实登录、统一接口选择、版本定义切换、普通与匿名拒绝、权限过期写入、历史交互及 1280px／390px 布局 |
| 空库安装 | 全部 7 个迁移成功，默认单版本时逻辑接口和运行定义一一对应 |

浏览器中的长历史分页、部分失败与恢复状态使用受控响应检查交互；数据库回滚和双版本路由另由真实后端验证。完整浏览器说明与实拍见配套前端的 `docs/api-governance.md`。

真实网络验收包含静态服务发现和开启鉴权的单节点 Nacos；完整系统流程结果见配套前端的 `docs/system-regression-2026-12-07.md`。未实测 Nacos 多节点高可用故障切换或完整生产滚动发布，也不构成零窗口发布准入证明。此次未提交、推送或部署上线。
