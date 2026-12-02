package com.eighteenChen.standalone;

import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.feign.client.AliyunCodeControllerClient;
import com.eighteenChen.framework.feign.client.EmailControllerClient;
import com.eighteenChen.framework.feign.client.GetTokenClient;
import com.eighteenChen.service.AuthService;
import com.eighteenChen.service.EmailVerificationService;
import com.eighteenChen.service.SmsVerificationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class LocalServiceClients {

    @Bean
    GetTokenClient localTokenClient(AuthService authService) {
        return account -> Result.success(authService.login(account));
    }

    @Bean
    AliyunCodeControllerClient localSmsClient(SmsVerificationService verification) {
        return new AliyunCodeControllerClient() {
            @Override
            public Result SendingPhoneCode(String value) {
                return verification.sendCode(value);
            }

            @Override
            public String GetPhoneCode(String key, String value) {
                return verification.verifyCode(key, value);
            }
        };
    }

    @Bean
    EmailControllerClient localEmailClient(EmailVerificationService verification) {
        return new EmailControllerClient() {
            @Override
            public Result PathEmailNotice(String username, String email) {
                return verification.sendCode(username, email);
            }

            @Override
            public Result SendingPhoneCode(String username, String email) {
                return verification.sendCode(username, email);
            }

            @Override
            public String GetPhoneCode(String username, String email, String value) {
                return verification.verifyCode(username, email, value);
            }
        };
    }
}
