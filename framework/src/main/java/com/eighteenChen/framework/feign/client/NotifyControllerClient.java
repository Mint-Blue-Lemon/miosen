package com.eighteenChen.framework.feign.client;

import com.eighteenChen.MessagingEntity.dto.NotifyUserRequestDTO;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.feign.config.FeignConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(value = "Messaging", contextId = "messagingNotifyClient", configuration = FeignConfiguration.class)
public interface NotifyControllerClient {

    @PostMapping("/messaging/internal/notify/user")
    Result<Map<String, Boolean>> sendToUser(@RequestBody NotifyUserRequestDTO request);
}
