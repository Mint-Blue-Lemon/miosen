package com.eighteenChen.framework.common.util.time;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

@Component
@RefreshScope
public class TokenTimeUtil implements ApplicationContextAware {
    private static ApplicationContext context;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        context = applicationContext;
    }

    // jwt前缀
    @Value("${miosen.deploy.jwt.expire-time:24h}")
    private String effectiveTime;

    @Value("${miosen.auth.access-token-expire:15m}")
    private String accessTokenExpire;

    @Value("${miosen.auth.refresh-token-expire:7d}")
    private String refreshTokenExpire;

    /**
     * 获取默认Token过期时间（毫秒）- 向后兼容
     */
    public static Long getMillisecondsTime(){
        TokenTimeUtil tokenTimeUtil = context.getBean(TokenTimeUtil.class);
        return tokenTimeUtil.getEffectiveTime();
    }

    /**
     * 获取Access Token过期时间（毫秒）
     */
    public static Long getAccessTokenMillisecondsTime(){
        TokenTimeUtil tokenTimeUtil = context.getBean(TokenTimeUtil.class);
        return parseTime(tokenTimeUtil.accessTokenExpire, "15m");
    }

    /**
     * 获取Refresh Token过期时间（毫秒）
     */
    public static Long getRefreshTokenMillisecondsTime(){
        TokenTimeUtil tokenTimeUtil = context.getBean(TokenTimeUtil.class);
        return parseTime(tokenTimeUtil.refreshTokenExpire, "7d");
    }

    /**
     * 获取Access Token过期时间（秒）
     */
    public static Long getAccessTokenExpireSeconds(){
        return getAccessTokenMillisecondsTime() / 1000;
    }

    private Long getEffectiveTime(){
        return parseTime(effectiveTime, "24h");
    }

    /**
     * 解析时间字符串为毫秒数
     * 支持 s（秒）、m（分钟）、h（小时）、d（天）
     * @param timeStr 时间字符串
     * @param defaultValue 默认值（当 timeStr 为空时使用）
     */
    private static Long parseTime(String timeStr, String defaultValue){
        if(timeStr == null || timeStr.isEmpty()){
            timeStr = defaultValue;
        }
        int value = Integer.parseInt(timeStr.substring(0, timeStr.length() - 1));
        String unit = timeStr.substring(timeStr.length() - 1);
        switch (unit) {
            case "s":
                return value * 1000L;
            case "m":
                return value * 60L * 1000L;
            case "h":
                return value * 60L * 60L * 1000L;
            case "d":
                return value * 24L * 60L * 60L * 1000L;
            default:
                throw new IllegalStateException("不支持的时间单位: " + unit);
        }
    }

}
