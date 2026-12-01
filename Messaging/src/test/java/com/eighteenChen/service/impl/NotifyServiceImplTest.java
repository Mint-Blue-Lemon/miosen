package com.eighteenChen.service.impl;

import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.NotifyConfig;
import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.MessagingEntity.enums.NotifyDeliveryStatus;
import com.eighteenChen.service.INotifyChannelTemplateService;
import com.eighteenChen.service.INotifyConfigService;
import com.eighteenChen.service.INotifyConfigVarService;
import com.eighteenChen.service.INotifyDeliveryService;
import com.eighteenChen.service.NotifyDeliveryProcessor;
import com.eighteenChen.service.TemplateRenderService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotifyServiceImplTest {

    @Mock
    private INotifyConfigService notifyConfigService;
    @Mock
    private INotifyChannelTemplateService channelTemplateService;
    @Mock
    private INotifyConfigVarService configVarService;
    @Mock
    private TemplateRenderService templateRenderService;
    @Mock
    private INotifyDeliveryService deliveryService;
    @Mock
    private NotifyDeliveryProcessor deliveryProcessor;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private NotifyServiceImpl notifyService;

    @Test
    void shouldReportChannelFailureAfterDeliveryWasPersisted() throws Exception {
        NotifyConfig config = new NotifyConfig();
        config.setId(1L);
        config.setBizType("NOTIFICATION");
        config.setStatus(0);
        NotifyChannelTemplate template = new NotifyChannelTemplate();
        template.setId(2L);
        template.setStatus(0);
        template.setTitleTemplate("title");
        template.setContentTemplate("content");
        NotifyDelivery registered = new NotifyDelivery();
        registered.setId(7L);
        registered.setStatus(NotifyDeliveryStatus.PENDING);

        when(notifyConfigService.findByCode("AI_REQUIREMENT_COMPLETED")).thenReturn(config);
        when(channelTemplateService.findByConfigIdAndChannel(1L, "site")).thenReturn(template);
        when(configVarService.findByConfigId(1L)).thenReturn(List.of());
        when(templateRenderService.render("title", Map.of())).thenReturn("Rendered title");
        when(templateRenderService.render("content", Map.of())).thenReturn("Rendered content");
        when(objectMapper.writeValueAsString(Map.of())).thenReturn("{}");
        when(deliveryService.register(any(NotifyDelivery.class))).thenReturn(registered);
        when(deliveryProcessor.deliver(7L)).thenReturn(false);

        boolean result = notifyService.send(
                "AI_REQUIREMENT_COMPLETED", "site", 9L, Map.of(), null);

        assertFalse(result);
    }
}
