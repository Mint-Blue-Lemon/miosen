package com.eighteenChen.controller;

import com.eighteenChen.MessagingEntity.dto.NotifyChannelTemplateSaveDTO;
import com.eighteenChen.MessagingEntity.dto.NotifyConfigSaveDTO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.service.INotifyChannelTemplateService;
import com.eighteenChen.service.INotifyConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class NotifyMaintenanceWriteTest {

    @Test
    void deleteUsesTheExistingTransactionalDependencyCleanup() {
        INotifyConfigService service = mock(INotifyConfigService.class);
        NotifyConfigController controller = new NotifyConfigController();
        ReflectionTestUtils.setField(controller, "notifyConfigService", service);
        when(service.deleteConfig(7L)).thenReturn(true);

        controller.delete(7L);

        verify(service).deleteConfig(7L);
        verify(service, never()).removeById(7L);
    }

    @Test
    void templateWritesUseChannelAndAccountValidation() {
        INotifyChannelTemplateService service = mock(INotifyChannelTemplateService.class);
        NotifyChannelTemplateController controller = new NotifyChannelTemplateController();
        ReflectionTestUtils.setField(controller, "channelTemplateService", service);
        NotifyChannelTemplateSaveDTO request = new NotifyChannelTemplateSaveDTO();
        when(service.saveTemplate(request)).thenThrow(new IllegalArgumentException("invalid channel"));

        assertThatThrownBy(() -> controller.saveOrUpdate(request))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("invalid channel");
        verify(service).saveTemplate(request);
        verify(service, never()).saveOrUpdate(any());
    }

    @Test
    void staleConfigurationWriteCannotReturnSuccess() {
        INotifyConfigService service = mock(INotifyConfigService.class);
        NotifyConfigController controller = new NotifyConfigController();
        ReflectionTestUtils.setField(controller, "notifyConfigService", service);
        NotifyConfigSaveDTO request = new NotifyConfigSaveDTO();
        when(service.saveOrUpdateConfig(request)).thenReturn(false);

        assertThatThrownBy(() -> controller.saveOrUpdate(request))
                .isInstanceOf(ValidationException.class);
    }
}
