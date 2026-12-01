package com.eighteenChen.service.channel;

public interface ChannelDispatcher {
    ChannelSendResult dispatch(ChannelMessage message);
}
