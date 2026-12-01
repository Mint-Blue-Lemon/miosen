package com.eighteenChen.gateway.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

@Configuration
@Slf4j
public class RateLimiterConfig {

    RateLimiterConfig(){
        log.info("限流配置加载");
    }

    /**
     * 显式定义 RedisRateLimiter
     * 参数：replenishRate(每秒填充速率), burstCapacity(突发容量), requestedTokens(每次请求消耗令牌数)
     */
    @Bean
    public RedisRateLimiter redisRateLimiter() {
        return new RedisRateLimiter(10, 20L, 1);
    }

    /**
     * 根据用户ip限流规则
     * @return
     */
    @Primary
    @Bean(value = "remoteAddrKeyResolver")
    public KeyResolver remoteAddrKeyResolver(){
        return exchange -> {
            String hostAddress=exchange.getRequest()
                    .getRemoteAddress()
                    .getAddress()
                    .getHostAddress();
            log.info("限流IP: {}", hostAddress);
            return Mono.just(hostAddress);
        };
    }
    /**
     * 根据Path限流
     *
     * @return 限流键
     */
    @Bean(value = "pathKeyResolver")
    public KeyResolver pathKeyResolver() {
        return exchange -> Mono.just(exchange.getRequest().getPath().toString());
    }


}
