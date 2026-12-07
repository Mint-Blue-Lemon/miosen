package com.eighteenChen.framework.web.service;

import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.security.api.ApiVersions;
import com.eighteenChen.framework.web.config.ApiVersionWebConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ApiVersionRoutingTest {
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class WebConfig implements WebMvcConfigurer {
        @Bean Controller controller() { return new Controller(); }
        @Override public void configureApiVersioning(ApiVersionConfigurer configurer) {
            ApiVersionProperties properties = new ApiVersionProperties();
            properties.setSupportedVersions(List.of("1.0", "2.0", "3.0"));
            new ApiVersionWebConfiguration(properties, false).configureApiVersioning(configurer);
        }
    }

    @RestController
    static class Controller {
        @GetMapping(value = "/same", version = "1.0") String old() { return "old"; }
        @GetMapping(value = "/same", version = "2.0") String next() { return "next"; }
        @GetMapping(value = "/baseline", version = "1.0+") String baseline() { return "baseline"; }
        @GetMapping(value = "/baseline", version = "2.0") String cap() { return "cap"; }
        @GetMapping("/unversioned") String common() { return "common"; }
    }

    @Test void springSelectsExactVersionsKeepsStableDefaultAndCapsBaselines() throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            context.register(WebConfig.class);
            context.refresh();
            var mvc = MockMvcBuilders.webAppContextSetup(context).build();
            mvc.perform(get("/same")).andExpect(status().isOk()).andExpect(content().string("old"));
            mvc.perform(get("/same").header(ApiVersions.HEADER, "2.0")).andExpect(status().isOk()).andExpect(content().string("next"));
            mvc.perform(get("/same").header(ApiVersions.HEADER, "3.0")).andExpect(status().isBadRequest());
            mvc.perform(get("/baseline").header(ApiVersions.HEADER, "1.0")).andExpect(status().isOk()).andExpect(content().string("baseline"));
            mvc.perform(get("/baseline").header(ApiVersions.HEADER, "3.0")).andExpect(status().isBadRequest());
            mvc.perform(get("/unversioned").header(ApiVersions.HEADER, "2.0")).andExpect(status().isOk());
            mvc.perform(get("/unversioned").header(ApiVersions.HEADER, "4.0")).andExpect(status().isBadRequest());
        }
    }

    @Test void discoveryRejectsAmbiguousVersionMetadataAndRequestsRejectLists() {
        ApiVersionProperties properties = new ApiVersionProperties();
        properties.setSupportedVersions(List.of("1.0", "2.0"));
        assertThrows(IllegalArgumentException.class, () -> new ApiVersionWebConfiguration(properties, true));
        assertThrows(IllegalArgumentException.class, () -> ApiVersions.resolve(List.of("1", "2"), "1"));
        assertThrows(IllegalArgumentException.class, () -> ApiVersions.normalize("1,2"));
        assertThrows(IllegalArgumentException.class, () -> ApiVersions.normalize("1+"));
        assertEquals("2.0.0", ApiVersions.normalize("v2"));
    }
}
