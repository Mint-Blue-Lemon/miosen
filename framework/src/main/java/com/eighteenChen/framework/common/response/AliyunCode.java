package com.eighteenChen.framework.common.response;

import cn.hutool.core.util.StrUtil;
import com.aliyuncs.DefaultAcsClient;
import com.aliyuncs.IAcsClient;
import com.aliyuncs.dysmsapi.model.v20170525.SendSmsRequest;
import com.aliyuncs.dysmsapi.model.v20170525.SendSmsResponse;
import com.aliyuncs.exceptions.ClientException;
import com.aliyuncs.profile.DefaultProfile;
import com.eighteenChen.Information;

/**
 * 供旧版认证和消息服务使用的阿里云短信适配器。
 */
public final class AliyunCode {

    private static String accessKeyId;
    private static String accessKeySecret;
    private static String regionId = "cn-hangzhou";

    private AliyunCode() {
    }

    public static void init(String region, String keyId, String keySecret) {
        regionId = StrUtil.blankToDefault(region, "cn-hangzhou");
        accessKeyId = keyId;
        accessKeySecret = keySecret;
    }

    public static boolean sending(Information information) {
        return sendingResult(information).success();
    }

    public static SmsSendResult sendingResult(Information information) {
        return sendingResult(information, regionId, accessKeyId, accessKeySecret);
    }

    public static SmsSendResult sendingResult(Information information, String region,
                                               String keyId, String keySecret) {
        if (StrUtil.isBlank(keyId) || StrUtil.isBlank(keySecret)) {
            return SmsSendResult.failure("SMS_CREDENTIALS_MISSING",
                    "Aliyun SMS credentials are not configured", null);
        }

        IAcsClient client = new DefaultAcsClient(
                DefaultProfile.getProfile(StrUtil.blankToDefault(region, "cn-hangzhou"), keyId, keySecret));
        SendSmsRequest request = new SendSmsRequest();
        request.setPhoneNumbers(information.getPhoneNumbers());
        request.setSignName(information.getSignName());
        request.setTemplateCode(information.getCode());
        request.setTemplateParam(StrUtil.blankToDefault(
                information.getTemplateParamJson(),
                "{\"code\":\"" + information.getParam() + "\"}"));

        try {
            SendSmsResponse response = client.getAcsResponse(request);
            boolean success = "OK".equalsIgnoreCase(response.getCode());
            return new SmsSendResult(success, response.getCode(), response.getMessage(),
                    response.getRequestId(), response.getBizId());
        } catch (ClientException e) {
            return SmsSendResult.failure(e.getErrCode(), e.getErrMsg(), e.getRequestId());
        }
    }

    public record SmsSendResult(
            boolean success,
            String code,
            String message,
            String requestId,
            String serialNo) {

        public static SmsSendResult failure(String code, String message, String requestId) {
            return new SmsSendResult(false, code, message, requestId, null);
        }
    }
}
