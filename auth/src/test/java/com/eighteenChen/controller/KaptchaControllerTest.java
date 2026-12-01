package com.eighteenChen.controller;

import com.eighteenChen.framework.common.redis.RedisUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KaptchaControllerTest {
    @Test
    void rendersJpegAndStoresExpiringCode() throws Exception {
        RedisUtils redis = mock(RedisUtils.class);
        MockHttpServletResponse response = new MockHttpServletResponse();
        new KaptchaController(redis).defaultKaptcha(response);

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(redis).setEx(anyString(), code.capture(), eq(10L), eq(TimeUnit.MINUTES));
        assertTrue(code.getValue().matches("[2-9A-HJ-NP-Z]{5}"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertEquals("image/jpeg", response.getContentType());
        var image = ImageIO.read(new ByteArrayInputStream(response.getContentAsByteArray()));
        assertEquals(150, image.getWidth());
        assertEquals(40, image.getHeight());
    }

    @Test
    void verificationConsumesTheCode() {
        RedisUtils redis = mock(RedisUtils.class);
        when(redis.getAndDelete(anyString())).thenReturn("TEST2", (String) null);
        KaptchaController controller = new KaptchaController(redis);

        assertEquals(true, controller.ifCode("TEST2").getData());
        assertEquals(false, controller.ifCode("TEST2").getData());
    }
}
