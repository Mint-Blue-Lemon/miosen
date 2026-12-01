package com.eighteenChen.framework.common.util;

import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.springframework.stereotype.Component;

import java.util.Collection;

/**
 * 基于Redisson的用户名布隆过滤器
 * 存储在Redis中，多实例共享
 */
@Slf4j
@Component
public class UsernameBloomFilter {

    private static final String BLOOM_FILTER_NAME = "user:bloom:username";
    private static final long EXPECTED_INSERTIONS = 10000L;
    private static final double FALSE_POSITIVE_RATE = 0.01;

    private final RBloomFilter<String> bloomFilter;

    public UsernameBloomFilter(RedissonClient redissonClient) {
        this.bloomFilter = redissonClient.getBloomFilter(BLOOM_FILTER_NAME, StringCodec.INSTANCE);
        log.info("用户名布隆过滤器初始化");
    }

    /**
     * 初始化布隆过滤器（幂等，多次调用安全）
     */
    public void tryInit() {
        bloomFilter.tryInit(EXPECTED_INSERTIONS, FALSE_POSITIVE_RATE);
    }

    /**
     * 批量添加用户名到布隆过滤器
     */
    public void init(Collection<String> usernames) {
        tryInit();
        for (String username : usernames) {
            bloomFilter.add(username);
        }
        log.info("布隆过滤器已加载 {} 个用户名", usernames.size());
    }

    /**
     * 检查用户名是否可能存在
     */
    public boolean mightContain(String username) {
        return bloomFilter.contains(username);
    }

    /**
     * 添加单个用户名（注册时调用）
     */
    public void put(String username) {
        tryInit();
        bloomFilter.add(username);
    }
}
