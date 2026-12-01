package com.eighteenChen.service;

import java.util.Map;

/**
 * 统一的通知发送入口。
 */
public interface NotifyService {

    default boolean send(String configCode, String channel, Long userId,
                         Map<String, String> variables, String recipient) {
        return send(configCode, channel, userId, variables, recipient, null);
    }

    /**
 * 发送一条渠道通知。填写业务键后，同一渠道的重试和重复业务事件都可以保持幂等。
     */
    boolean send(String configCode, String channel, Long userId,
                 Map<String, String> variables, String recipient, String businessKey);
}
