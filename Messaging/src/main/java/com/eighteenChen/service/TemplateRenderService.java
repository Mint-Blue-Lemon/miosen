package com.eighteenChen.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 模板渲染引擎 - 替换 ${varName} 变量占位符
 */
@Service
public class TemplateRenderService {

    private static final Pattern PATTERN = Pattern.compile("\\$\\{([^}]+)}");

    /**
     * 渲染模板，将 ${varName} 替换为 variables 中对应的值
     * @param template 模板字符串
     * @param variables 变量映射
     * @return 渲染后的字符串
     */
    public String render(String template, Map<String, String> variables) {
        if (template == null || variables == null) {
            return template;
        }
        Matcher matcher = PATTERN.matcher(template);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String varName = matcher.group(1);
            String value = variables.get(varName);
            if (value != null) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(value));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
