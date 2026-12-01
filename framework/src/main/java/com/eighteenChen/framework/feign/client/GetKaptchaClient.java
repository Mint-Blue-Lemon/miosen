package com.eighteenChen.framework.feign.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.eighteenChen.framework.feign.config.FeignConfiguration;
import com.eighteenChen.framework.common.response.Result;

@FeignClient(value = "auth", contextId = "authKaptchaClient", configuration = FeignConfiguration.class)
public interface GetKaptchaClient {

    /**
     * 验证图片验证码
     * @param code 图片验证码
     * @return 校验结果
     */
    @GetMapping("common/image/{code}")
    public Result ifCode(@PathVariable("code") String code);
}
