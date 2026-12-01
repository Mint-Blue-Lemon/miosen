package com.eighteenChen.Config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 公开账号和租户注册策略。 */
@Data
@Component
@ConfigurationProperties(prefix = "miosen.registration")
public class RegistrationProperties {

    private boolean enabled = true;
    private boolean passwordEnabled = true;
    private boolean socialEnabled = true;
    private boolean tenantSelfServiceEnabled = false;
    private boolean invitationEnabled = true;
    private boolean requireContactVerification = false;
    private boolean requireTenantApproval = false;
}
