package com.eighteenChen.framework.feign.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.eighteenChen.framework.feign.config.FeignConfiguration;
import com.eighteenChen.framework.common.response.Result;

@FeignClient(value = "Messaging", contextId = "messagingEmailClient", configuration = FeignConfiguration.class)
public interface EmailControllerClient {

    /**
     * 获取邮箱验证码
     * @param email 邮箱
     * @param username 用户名
     * @return 发送结果
     */
    @GetMapping("/messaging/email/code/activation/{username}/{email}")
    Result PathEmailNotice( @PathVariable("username") String username,@PathVariable String email);

    /**
     * 用户注册
     * @param email 邮箱
     * @param username 用户名
     * @return 发送结果
     */
    @GetMapping("/messaging/email/code/generate/{username}/{email}")
    Result SendingPhoneCode(@PathVariable("username") String username,@PathVariable("email") String email);


    /**
     * 验证验证码
     * @param username 用户名
     * @param value 验证码
     * @return 校验结果
     */
    //验证码验证逻辑
    @GetMapping("/messaging/email/code/checking/{username}/{email}/{value}")
    public String GetPhoneCode(@PathVariable String username, @PathVariable String email,@PathVariable String value);

}
