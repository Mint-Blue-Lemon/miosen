package com.eighteenChen.service.channel;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component("siteChannelHandler")
@Slf4j
public class SiteChannelHandler implements ChannelHandler {

    @Override
    public ChannelSendResult send(ChannelMessage message) {
        log.debug("Site notification accepted: deliveryId={}, title={}",
                message.deliveryId(), message.title());
        return ChannelSendResult.ok();
    }
}
