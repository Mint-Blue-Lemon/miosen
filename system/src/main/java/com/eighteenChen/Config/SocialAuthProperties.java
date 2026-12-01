package com.eighteenChen.Config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 第三方登录和账号绑定的浏览器跳转配置。 */
@Data
@Component
@ConfigurationProperties(prefix = "miosen.social")
public class SocialAuthProperties {

    /**
     * 管理端前端地址，不要带末尾斜杠。
     * 生产部署应通过 MIOSEN_SOCIAL_FRONTEND_BASE_URL 覆盖该值。
     */
    private String frontendBaseUrl = "http://localhost:5186";
}
