package com.eighteenChen.Client;

import com.eighteenChen.framework.feign.config.FeignConfiguration;
import com.eighteenChen.framework.common.response.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@FeignClient(value = "Consumer" , configuration = FeignConfiguration.class)
public interface UserControllerClient {

    @PostMapping("consumer/user/activate/{username}/{email}")
    Result UserActivate( @PathVariable("username") String username,@PathVariable("email") String email);

}
