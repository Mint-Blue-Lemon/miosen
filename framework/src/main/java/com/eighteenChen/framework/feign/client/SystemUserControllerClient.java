package com.eighteenChen.framework.feign.client;

import com.eighteenChen.UserEntity.vo.UserContactVO;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.feign.config.FeignConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(value = "system", contextId = "systemUserClient", configuration = FeignConfiguration.class)
public interface SystemUserControllerClient {

    @GetMapping("/management/user/internal/{userId}/contact")
    Result<UserContactVO> getContact(@PathVariable("userId") Long userId);
}
