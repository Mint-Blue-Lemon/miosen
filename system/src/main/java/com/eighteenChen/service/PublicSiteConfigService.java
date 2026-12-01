package com.eighteenChen.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/** 网站公开信息只读取固定白名单，不能按访客参数查询任意系统配置。 */
@Service
public class PublicSiteConfigService {
    private final IConfigService configService;

    public PublicSiteConfigService(IConfigService configService) {
        this.configService = configService;
    }

    public Map<String, String> getFooter() {
        Map<String, String> footer = new LinkedHashMap<>();
        for (String field : new String[]{"title", "description", "companyName", "contactPhone",
                "icpNumber", "copyrightText", "footerNote"}) {
            String value = configService.getValueByKey("site." + field);
            footer.put(field, value == null ? "" : value.trim());
        }
        return footer;
    }
}
