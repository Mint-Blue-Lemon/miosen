package com.eighteenChen.service.channel;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
public class ChannelDispatcherImpl implements ChannelDispatcher {

    private final Map<String, ChannelHandler> handlerMap;

    public ChannelDispatcherImpl(Map<String, ChannelHandler> handlerMap) {
        this.handlerMap = handlerMap;
    }

    @Override
    public ChannelSendResult dispatch(ChannelMessage message) {
        String beanName = message.channel() + "ChannelHandler";
        ChannelHandler handler = handlerMap.get(beanName);
        if (handler == null) {
            log.error("Channel handler not found: {}", beanName);
            return ChannelSendResult.failure("CHANNEL_HANDLER_NOT_FOUND", beanName);
        }
        try {
            return handler.send(message);
        } catch (Exception e) {
            log.error("Channel dispatch failed: deliveryId={}, channel={}",
                    message.deliveryId(), message.channel(), e);
            return ChannelSendResult.failure("CHANNEL_DISPATCH_EXCEPTION", e.getMessage());
        }
    }
}
