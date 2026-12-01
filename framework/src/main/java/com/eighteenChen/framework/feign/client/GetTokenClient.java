package com.eighteenChen.framework.feign.client;

import com.eighteenChen.framework.common.response.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.feign.config.FeignConfiguration;

@FeignClient(value = "auth", contextId = "authTokenClient", configuration = FeignConfiguration.class)
public interface GetTokenClient {
    @PostMapping("common/auth/login")
    Result<?> login(@RequestBody LoginUser account);
}
