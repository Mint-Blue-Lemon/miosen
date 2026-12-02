# 部署与升级

这里的部署样例不需要 Nacos、Kubernetes 或原产品环境。先按[启动文档](local-start.md)建立独立空库并完成构建。只有 Nginx 对外提供站点和 API；应用端口、MySQL 和 Redis 不向公网开放。

## 启动与反代

1. 使用专用系统账户和服务管理器启动应用。默认仅启动 `standalone-1.0-SNAPSHOT.jar`；若要分进程部署，按文档依次启动 system、auth、Messaging 与 Gateway。配置数据库、Redis、JWT 密钥和租户模式，同机反代时保留 `CORE_BIND_ADDRESS=127.0.0.1`。首次初始化后，从单体或 system 的服务配置移除 `CORE_ADMIN_PASSWORD`。
2. 将 `miosen-vue` 的 `dist/` 部署到专用站点目录，采用前端仓库的 `deploy/nginx/core.conf`，把 `root` 改成站点目录。配置自己的 `server_name`、443 监听与证书，80 仅跳转至 HTTPS。将 `CORE_ALLOWED_ORIGINS` 设为站点的确切 HTTPS 来源（例如 `https://core.example.com`）。三个 API 前缀保持原样转给单体或网关，默认上游均为 `127.0.0.1:18091`。API 不应回退为 SPA 页面。
3. 运行 `nginx -t` 后再重载。打开 `/login` 并刷新，确认管理页面直达也可加载。确认 `/management/user/login` 返回登录配置而非 HTML、匿名访问 `/management/user/page` 被拒绝，且未找到的 `/assets/` 文件返回 404。

Nginx 样例的上传上限与后端的 `101MB` 请求上限配套。确认没有覆盖应用已设置的下载响应头。样例会覆盖客户端提供的转发 IP 请求头；若前面还有受控的反代，只能从该反代的已知地址信任真实 IP。第三方登录使用正确的 `CORE_FRONTEND_URL` 和供应商 HTTPS 回调地址。默认不开放自助注册，外部渠道需单独配置与验收。

## 备份与升级

- 部署前决定是否启用租户隔离。在有数据后切换开关不是迁移方案；有多个租户数据时不得直接关闭。
- 使用专用数据库账号与 Redis 实例；连接远程 MySQL 时要求 TLS 并校验证书，与其他应用隔离 Redis、凭据和网络访问。备份数据库、上传目录和签名/渠道加密密钥，备份与密钥单独加密保管，不存入项目目录。
- 升级前，将备份恢复到隔离环境，用新版本的单体或 system 验证 Liquibase，再测试管理员登录和权限。不要修改已执行的迁移脚本或删除校验记录。MySQL DDL 可能已部分提交；生产回退使用升级前验证过的备份和对应版本，而不是只替换 JAR。
- 互换拓扑时，先在独立环境验证同版本能复用数据库和上传目录。停掉旧拓扑后再启动新拓扑，保留相同的数据库、Redis、JWT 密钥、租户开关和文件目录。不要并行启动两套应用写同一个库；也不要为了切换拓扑而关闭租户隔离。
