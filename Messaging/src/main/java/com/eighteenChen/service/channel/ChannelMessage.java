package com.eighteenChen.service.channel;

public record ChannelMessage(
        Long deliveryId,
        Long channelAccountId,
        String configCode,
        String channel,
        String recipient,
        String title,
        String content,
        String providerTemplateCode,
        String providerSignName,
        String providerParams) {

    public ChannelMessage(Long deliveryId, String configCode, String channel, String recipient,
                          String title, String content, String providerTemplateCode,
                          String providerSignName, String providerParams) {
        this(deliveryId, null, configCode, channel, recipient, title, content,
                providerTemplateCode, providerSignName, providerParams);
    }

    public ChannelMessage(String configCode, String channel, String recipient,
                          String title, String content, String providerTemplateCode,
                          String providerSignName, String providerParams) {
        this(null, null, configCode, channel, recipient, title, content,
                providerTemplateCode, providerSignName, providerParams);
    }
}
