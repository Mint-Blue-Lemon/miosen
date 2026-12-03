package com.eighteenChen.framework.feign.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.eighteenChen.framework.feign.config.FeignConfiguration;
import com.eighteenChen.framework.common.response.Result;

@FeignClient(value = "auth", contextId = "authSmsCodeClient", configuration = FeignConfiguration.class)
public interface AliyunCodeControllerClient {

    /**
     * 发送手机验证码
     * @param value 手机号码
     * @return 发送结果
     */
    @PostMapping("common/redis15/generate")
    Result SendingPhoneCode(@RequestParam("value") String value);


    /**
     * 验证验证码
     * @param key 手机号码
     * @param value 验证码
     * @return 校验结果
     */
    @PostMapping("common/redis15/checking")
    String GetPhoneCode(@RequestParam("key") String key,@RequestParam("value") String value);
}
