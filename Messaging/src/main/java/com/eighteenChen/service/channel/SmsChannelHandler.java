package com.eighteenChen.service.channel;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.Information;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.config.AliyunSmsProperties;
import com.eighteenChen.framework.common.response.AliyunCode;
import com.eighteenChen.service.INotifyChannelAccountService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component("smsChannelHandler")
@Slf4j
public class SmsChannelHandler implements ChannelHandler {

    private final AliyunSmsProperties properties;
    private final INotifyChannelAccountService accountService;

    @Autowired
    public SmsChannelHandler(AliyunSmsProperties properties, INotifyChannelAccountService accountService) {
        this.properties = properties;
        this.accountService = accountService;
    }

    SmsChannelHandler(AliyunSmsProperties properties) {
        this(properties, null);
    }

    @Override
    public ChannelSendResult send(ChannelMessage message) {
        NotifyChannelAccount account = accountService == null ? null
                : accountService.findAvailable(message.channelAccountId(), "sms");

        boolean hasCredentials = account != null || properties.hasCredentials();
        if (!hasCredentials) {
            log.error("SMS notification is not configured: credentials missing, configCode={}", message.configCode());
            return ChannelSendResult.failure(
                    "SMS_CREDENTIALS_MISSING",
                    "短信服务未配置：请在平台通知渠道账户或 Nacos 中配置阿里云 AccessKey ID/Secret");
        }

        String templateCode = StrUtil.blankToDefault(
                message.providerTemplateCode(), properties.getDefaultTemplateCode());
        if (StrUtil.isBlank(templateCode)) {
            log.error("SMS notification is not configured: provider template code missing, configCode={}",
                    message.configCode());
            return ChannelSendResult.failure(
                    "SMS_TEMPLATE_MISSING",
                    "短信模板未配置：请为通知模板填写阿里云短信模板 Code（provider_template_code）");
        }

        String signName = StrUtil.blankToDefault(
                message.providerSignName(),
                account == null ? properties.getDefaultSignName() : account.getSignName());
        if (StrUtil.isBlank(signName)) {
            return ChannelSendResult.failure(
                    "SMS_SIGN_NAME_MISSING",
                    "短信签名未配置：请为通知模板或渠道账户填写阿里云短信签名（SignName）");
        }

        try {
            Information information = new Information();
            information.setPhoneNumbers(message.recipient());
            information.setCode(templateCode);
            information.setSignName(signName);
            information.setParam(message.content());
            information.setTemplateParamJson(message.providerParams());
            AliyunCode.SmsSendResult result = account == null
                    ? AliyunCode.sendingResult(information)
                    : AliyunCode.sendingResult(information, account.getRegionId(),
                            account.getAccessKeyId(), accountService.decryptSecret(account));
            return new ChannelSendResult(result.success(), result.code(),
                    readableMessage(result.code(), result.message()),
                    result.requestId(), result.serialNo());
        } catch (Exception e) {
            log.error("SMS notification failed: recipient={}", message.recipient(), e);
            return ChannelSendResult.failure("SMS_SEND_EXCEPTION", e.getMessage());
        }
    }

    /**
     * 将阿里云返回的常见错误码翻译为可操作的提示，便于管理后台直接排障。
     */
    private String readableMessage(String code, String message) {
        if (StrUtil.isBlank(code)) {
            return message;
        }
        return switch (code) {
            case "isv.PRODUCT_UN_SUBSCRIPT" ->
                    "阿里云短信服务尚未开通，请先在阿里云控制台开通短信服务（原错误：" + message + "）";
            case "isv.SMS_SIGNATURE_ILLEGAL", "isv.SIGN_NAME_ILLEGAL" ->
                    "短信签名不可用，请在阿里云控制台申请并通过签名审核后重新配置（原错误：" + message + "）";
            case "isv.SMS_TEMPLATE_ILLEGAL" ->
                    "短信模板不可用，请确认模板 Code 已审核通过且参数匹配（原错误：" + message + "）";
            case "isv.AMOUNT_NOT_ENOUGH" ->
                    "阿里云短信账户余额或套餐不足，请先充值（原错误：" + message + "）";
            case "isv.OUT_OF_SERVICE", "isv.ACCOUNT_ABNORMAL" ->
                    "阿里云短信账户状态异常或已停用，请检查账户状态（原错误：" + message + "）";
            default -> message;
        };
    }
}
