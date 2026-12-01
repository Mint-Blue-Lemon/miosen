package com.eighteenChen.service.channel;

public interface ChannelHandler {
    ChannelSendResult send(ChannelMessage message);
}
