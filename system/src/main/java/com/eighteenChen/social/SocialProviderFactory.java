package com.eighteenChen.social;

import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.response.Constants;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SocialProviderFactory {

    private final List<SocialProviderClient> providerClients;

    public SocialProviderFactory(List<SocialProviderClient> providerClients) {
        this.providerClients = providerClients;
    }

    public SocialProviderClient getProvider(String providerType) {
        return providerClients.stream()
                .filter(item -> item.getProviderType().equalsIgnoreCase(providerType))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(Constants.CODE_602, "未找到第三方登录提供方: " + providerType));
    }
}
