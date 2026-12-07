package com.eighteenChen;

import lombok.Data;

/** 登录页在认证前可读取的系统能力。 */
@Data
public class LoginConfigVO {

    private boolean tenantEnabled;
    private boolean registrationEnabled;
    private boolean passwordRegistrationEnabled;
    private boolean passwordCaptchaEnabled;
    private boolean socialRegistrationEnabled;
    private boolean tenantSelfServiceEnabled;
    private boolean invitationEnabled;
    private boolean contactVerificationRequired;
    private boolean tenantApprovalRequired;

    public LoginConfigVO(boolean tenantEnabled,
                         boolean registrationEnabled,
                         boolean socialRegistrationEnabled,
                         boolean tenantSelfServiceEnabled,
                         boolean invitationEnabled,
                         boolean contactVerificationRequired,
                         boolean tenantApprovalRequired) {
        this.tenantEnabled = tenantEnabled;
        this.registrationEnabled = registrationEnabled;
        this.socialRegistrationEnabled = socialRegistrationEnabled;
        this.tenantSelfServiceEnabled = tenantSelfServiceEnabled;
        this.invitationEnabled = invitationEnabled;
        this.contactVerificationRequired = contactVerificationRequired;
        this.tenantApprovalRequired = tenantApprovalRequired;
    }
}
