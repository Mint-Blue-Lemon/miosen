package com.eighteenChen.config;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.Information;
import com.eighteenChen.framework.common.response.AliyunCode;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * auth 服务使用的阿里云短信配置。
 *
 * <p>与 Messaging 共用 {@code miosen.messaging.sms.aliyun.*} 同一份 Nacos 配置，
 * 保证验证码短信的签名与模板只在一个地方维护。</p>
 */
@Slf4j
@Data
@Component
@ConfigurationProperties(prefix = "miosen.messaging.sms.aliyun")
public class AuthSmsProperties {

    private String regionId = "cn-hangzhou";
    private String accessKeyId;
    private String accessKeySecret;
    private String defaultSignName;
    private String defaultTemplateCode;

    @PostConstruct
    public void initialize() {
        if (StrUtil.isBlank(accessKeyId) || StrUtil.isBlank(accessKeySecret)) {
            log.warn("阿里云短信 AK/SK 未配置，验证码短信不可用");
            return;
        }
        AliyunCode.init(regionId, accessKeyId, accessKeySecret);
        log.info("阿里云短信已初始化，region={}，签名={}，模板={}", regionId,
                StrUtil.blankToDefault(defaultSignName, "默认"),
                StrUtil.blankToDefault(defaultTemplateCode, "默认"));
    }

    /**
     * 把配置里的签名和模板写进短信实体；未配置时保留实体自身的默认值。
     */
    public void applyTo(Information information) {
        if (information == null) {
            return;
        }
        if (StrUtil.isNotBlank(defaultSignName)) {
            information.setSignName(defaultSignName.trim());
        }
        if (StrUtil.isNotBlank(defaultTemplateCode)) {
            information.setCode(defaultTemplateCode.trim());
        }
    }
}