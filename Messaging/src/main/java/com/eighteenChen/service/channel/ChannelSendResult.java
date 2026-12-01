package com.eighteenChen.service.channel;

public record ChannelSendResult(
        boolean success,
        String code,
        String message,
        String providerRequestId,
        String providerSerialNo) {

    public static ChannelSendResult ok() {
        return new ChannelSendResult(true, "OK", null, null, null);
    }

    public static ChannelSendResult ok(String code, String message,
                                            String providerRequestId, String providerSerialNo) {
        return new ChannelSendResult(true, code, message, providerRequestId, providerSerialNo);
    }

    public static ChannelSendResult failure(String code, String message) {
        return new ChannelSendResult(false, code, message, null, null);
    }
}
