# 第三方登录与验证码

## 第三方登录

通过配置启用第三方平台后，授权页面回到 `/management/social/callback/{providerType}`。服务端只使用自己的供应商与前端回跳配置，从 Redis 一次性核销 `state`，再向供应商换取身份。已有绑定使用原账号；没有绑定则走已有账号绑定、注册或企业引导，不根据第三方返回的联系方式自动合并账号。企业编码、租户开关和邀请策略保持原规则。

已绑定账号成功回跳时，前端 URL 只携带 60 秒的一次性 `ticket`。前端清理 URL 后从 `POST /management/social/exchange` 换取会话。凭证只接受原回调的来源 IP 与设备类型，默认不缓存，不允许重放。该入口由动态接口登记为公开，其他系统权限不受影响。反代应统一外部地址与可信转发规则，日志不记录查询字符串或认证正文。前后端必须配对发布；旧版前端无法兑换新凭证，OAuth 过程中升级后应重新授权。

## 验证码

- 配对升级后，使用 `CORE_PASSWORD_CAPTCHA_ENABLED=true` 或 Nacos 公共配置 `miosen.auth.password-captcha-enabled: true`。登录前的系统配置返回实际开关；无需前端另设开关。默认关闭以兼容原有 API 客户端，公网部署建议启用。
- `GET /management/user/captcha?purpose=LOGIN` 或 `purpose=REGISTER` 返回独立图形和挑战编号。客户端提交 `captchaId`、`captchaCode`，后端在验证密码或创建账号前核销。五分钟到期、答错即换新。注册和登录不能互用；旧 `/common/image/**` 仅保留兼容，不作为登录凭据。
- 新设备的短信、邮箱验证码不复用于注册或找回密码。当前统一五分钟有效、同接收地址一分钟一次、24 小时最多十次、错误五次作废。并发提交只允许一次成功。升级期间旧验证码不迁移，重新获取即可；服务应同时更新，避免旧副本继续发放旧格式的验证码。

## 回归与出处

- 后端场景：`SocialStateServiceTest`、`SocialBindingServiceTest`、`UserControllerLoginTest`、`PasswordCaptchaServiceTest`。`SmsVerificationRedisTest` 在指定 `MIOSEN_TEST_REDIS_PORT` 的本机隔离 Redis 上运行，短信供应商使用模拟实现。
- 芋道参考源码固定在提交 `f98606225a4627c3557c3d1bdf3d11fec74e3c1f`：[账号认证](https://github.com/YunaiV/ruoyi-vue-pro/blob/f98606225a4627c3557c3d1bdf3d11fec74e3c1f/yudao-module-system/src/main/java/cn/iocoder/yudao/module/system/service/auth/AdminAuthServiceImpl.java)、[短信按场景核销](https://github.com/YunaiV/ruoyi-vue-pro/blob/f98606225a4627c3557c3d1bdf3d11fec74e3c1f/yudao-module-system/src/main/java/cn/iocoder/yudao/module/system/service/sms/SmsCodeServiceImpl.java)。参考的是提交时校验、使用场景隔离和条件核销，仍保留 Miosen 自己的认证实现。
- 上线前用独立测试账号检查厂商回调、第一次授权引导、已绑定直接登录、过期和重放；使用 test 渠道实际收一条短信和邮件校验模板。现有自动测试不等于已通过真实供应商的联调。
