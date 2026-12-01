package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.NotifyConfig;
import com.eighteenChen.MessagingEntity.NotifyConfigVar;
import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.MessagingEntity.enums.NotifyDeliveryStatus;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.service.INotifyChannelTemplateService;
import com.eighteenChen.service.INotifyConfigService;
import com.eighteenChen.service.INotifyConfigVarService;
import com.eighteenChen.service.INotifyDeliveryService;
import com.eighteenChen.service.NotifyDeliveryProcessor;
import com.eighteenChen.service.NotifyService;
import com.eighteenChen.service.TemplateRenderService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class NotifyServiceImpl implements NotifyService {

    private final INotifyConfigService notifyConfigService;
    private final INotifyChannelTemplateService channelTemplateService;
    private final INotifyConfigVarService configVarService;
    private final TemplateRenderService templateRenderService;
    private final INotifyDeliveryService deliveryService;
    private final NotifyDeliveryProcessor deliveryProcessor;
    private final ObjectMapper objectMapper;

    @Value("${miosen.messaging.delivery.max-attempts:3}")
    private int maxAttempts;

    public NotifyServiceImpl(INotifyConfigService notifyConfigService,
                             INotifyChannelTemplateService channelTemplateService,
                             INotifyConfigVarService configVarService,
                             TemplateRenderService templateRenderService,
                             INotifyDeliveryService deliveryService,
                             NotifyDeliveryProcessor deliveryProcessor,
                             ObjectMapper objectMapper) {
        this.notifyConfigService = notifyConfigService;
        this.channelTemplateService = channelTemplateService;
        this.configVarService = configVarService;
        this.templateRenderService = templateRenderService;
        this.deliveryService = deliveryService;
        this.deliveryProcessor = deliveryProcessor;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean send(String configCode, String channel, Long userId,
                        Map<String, String> variables, String recipient, String businessKey) {
        NotifyConfig config = notifyConfigService.findByCode(configCode);
        if (config == null || !isEnabled(config.getStatus())) {
            log.error("Notification config is missing or disabled: {}", configCode);
            return false;
        }

        NotifyChannelTemplate template = channelTemplateService.findByConfigIdAndChannel(
                config.getId(), channel);
        if (template == null || !isEnabled(template.getStatus())) {
            log.error("Notification channel template is missing or disabled: configCode={}, channel={}",
                    configCode, channel);
            return false;
        }
        if ("site".equals(channel) && userId == null) {
            log.error("Site notification requires userId: configCode={}", configCode);
            return false;
        }
        if (!"site".equals(channel) && StrUtil.isBlank(recipient)) {
            log.error("Notification recipient is missing: configCode={}, channel={}", configCode, channel);
            return false;
        }

        Map<String, String> safeVariables = variables == null ? Collections.emptyMap() : variables;
        if (!validateRequiredVariables(config.getId(), safeVariables)) {
            return false;
        }

        NotifyDelivery delivery = new NotifyDelivery();
        delivery.setRequestId(UUID.randomUUID().toString().replace("-", ""));
        delivery.setBusinessKey(normalizeBusinessKey(configCode, businessKey));
        delivery.setTenantId(TenantUtils.getTenantId());
        delivery.setConfigId(config.getId());
        delivery.setConfigCode(configCode);
        delivery.setBizType(config.getBizType());
        delivery.setChannelTemplateId(template.getId());
        delivery.setChannelAccountId(template.getChannelAccountId());
        delivery.setChannel(channel);
        delivery.setUserId(userId);
        delivery.setRecipient(recipient);
        delivery.setTitle(templateRenderService.render(template.getTitleTemplate(), safeVariables));
        delivery.setContent(templateRenderService.render(template.getContentTemplate(), safeVariables));
        delivery.setTemplateParams(toJson(safeVariables));
        delivery.setProviderTemplateCode(template.getProviderTemplateCode());
        delivery.setProviderSignName(template.getProviderSignName());
        delivery.setProviderParams(templateRenderService.render(
                template.getProviderParamsTemplate(), safeVariables));
        delivery.setStatus(NotifyDeliveryStatus.PENDING);
        delivery.setAttemptCount(0);
        delivery.setMaxAttempts(Math.max(1, maxAttempts));
        delivery.setCreateTime(new Date());
        delivery.setUpdateTime(new Date());
        delivery.setIsDeleted(0);

        NotifyDelivery registered = deliveryService.register(delivery);
        if (NotifyDeliveryStatus.SUCCESS.equals(registered.getStatus())) {
            return true;
        }
        return deliveryProcessor.deliver(registered.getId());
    }

    private boolean validateRequiredVariables(Long configId, Map<String, String> variables) {
        List<NotifyConfigVar> configuredVariables = configVarService.findByConfigId(configId);
        if (configuredVariables == null || configuredVariables.isEmpty()) {
            return true;
        }
        for (NotifyConfigVar variable : configuredVariables) {
            if (Integer.valueOf(1).equals(variable.getRequired())
                    && !variables.containsKey(variable.getVarCode())) {
                log.error("Required notification variable is missing: configId={}, variable={}",
                        configId, variable.getVarCode());
                return false;
            }
        }
        return true;
    }

    private String normalizeBusinessKey(String configCode, String businessKey) {
        return StrUtil.isBlank(businessKey) ? null : configCode + ":" + businessKey.trim();
    }

    private String toJson(Map<String, String> variables) {
        try {
            return objectMapper.writeValueAsString(variables);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("Notification variables cannot be serialized", e);
        }
    }

    private boolean isEnabled(Integer status) {
        return status == null || status == 0;
    }
}
