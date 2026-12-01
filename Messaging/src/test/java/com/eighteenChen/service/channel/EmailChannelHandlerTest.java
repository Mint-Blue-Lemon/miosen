package com.eighteenChen.service.channel;

import com.eighteenChen.service.EmailService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmailChannelHandlerTest {

    @Test
    void shouldPropagateEmailServiceFailure() {
        EmailService emailService = mock(EmailService.class);
        EmailChannelHandler handler = new EmailChannelHandler(emailService);
        when(emailService.sendSimpleEmail("title", "content", "customer@example.com"))
                .thenReturn(false);

        ChannelSendResult result = handler.send(new ChannelMessage(
                "AI_REQUIREMENT_COMPLETED", "email", "customer@example.com",
                "title", "content", null, null, null));

        assertFalse(result.success());
    }
}
