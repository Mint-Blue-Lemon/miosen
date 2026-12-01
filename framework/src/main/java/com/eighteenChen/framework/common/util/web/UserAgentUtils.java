package com.eighteenChen.framework.common.util.web;

import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;

import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//获取用户的系统信息工具类
public class UserAgentUtils {

    //获取用户的操作系统
    public static String getUserOperatingSystem(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        if (userAgent != null) {
            if (userAgent.contains("Windows")) {
                String osVersion = "Unknown";
                if (userAgent.contains("Windows NT 10.0")) {
                    osVersion = "10/11";
                } else if (userAgent.contains("Windows NT 6.3")) {
                    osVersion = "8.1";
                } else if (userAgent.contains("Windows NT 6.2")) {
                    osVersion = "8";
                } else if (userAgent.contains("Windows NT 6.1")) {
                    osVersion = "7";
                } else if (userAgent.contains("Windows NT 6.0")) {
                    osVersion = "Vista";
                } else if (userAgent.contains("Windows NT 5.2")) {
                    osVersion = "Server 2003";
                } else if (userAgent.contains("Windows NT 5.1")) {
                    osVersion = "XP";
                } else if (userAgent.contains("Windows NT 5.0")) {
                    osVersion = "2000";
                }
                return "Windows " + osVersion;
            } else if (userAgent.contains("Mac")) {
                String osVersion = "Unknown";
                if (userAgent.contains("Mac OS X 10_15")) {
                    osVersion = "macOS Catalina";
                } else if (userAgent.contains("Mac OS X 10_14")) {
                    osVersion = "macOS Mojave";
                } else if (userAgent.contains("Mac OS X 10_13")) {
                    osVersion = "macOS High Sierra";
                } else if (userAgent.contains("Mac OS X 10_12")) {
                    osVersion = "macOS Sierra";
                } else if (userAgent.contains("Mac OS X 10_11")) {
                    osVersion = "OS X El Capitan";
                } else if (userAgent.contains("Mac OS X 10_10")) {
                    osVersion = "OS X Yosemite";
                }
                return "Mac " + osVersion;
            } else if (userAgent.contains("Linux")) {
                return "Linux";
            } else if (userAgent.contains("Android")) {
                String osVersion = "Unknown";
                int startIndex = userAgent.indexOf("Android");
                if (startIndex != -1) {
                    int endIndex = userAgent.indexOf(";", startIndex);
                    if (endIndex != -1) {
                        osVersion = userAgent.substring(startIndex, endIndex).trim();
                    }
                }
                return "Android " + osVersion;
            } else if (userAgent.contains("iOS")) {
                String osVersion = "Unknown";
                int startIndex = userAgent.indexOf("OS");
                if (startIndex != -1) {
                    int endIndex = userAgent.indexOf(" ", startIndex);
                    if (endIndex != -1) {
                        osVersion = userAgent.substring(startIndex + 3, endIndex).trim().replace("_", ".");
                    }
                }
                return "iOS " + osVersion;
            } else {
                return "Unknown";
            }
        }
        return "Unknown";
    }


    //获取用户浏览器信息
    public static String getUserBrowser(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        if (userAgent != null) {
            if (userAgent.contains("MSIE")) {
                // 获取 Internet Explorer 版本
                Pattern pattern = Pattern.compile("MSIE (\\d+\\.\\d+)");
                Matcher matcher = pattern.matcher(userAgent);
                if (matcher.find()) {
                    return "Internet Explorer " + matcher.group(1);
                }
                return "Internet Explorer";
            } else if (userAgent.contains("Firefox")) {
                // 获取 Mozilla Firefox 版本
                Pattern pattern = Pattern.compile("Firefox/(\\d+\\.\\d+)");
                Matcher matcher = pattern.matcher(userAgent);
                if (matcher.find()) {
                    return "Mozilla Firefox " + matcher.group(1);
                }
                return "Mozilla Firefox";
            } else if (userAgent.contains("Edg")) {
                // 获取 Microsoft Edge 版本
                Pattern pattern = Pattern.compile("Edg/(\\d+\\.\\d+)");
                Matcher matcher = pattern.matcher(userAgent);
                if (matcher.find()) {
                    return "Microsoft Edge " + matcher.group(1);
                }
                return "Microsoft Edge";
            } else if (userAgent.contains("Chrome")) {
                // 获取 Google Chrome 版本
                Pattern pattern = Pattern.compile("Chrome/(\\d+\\.\\d+)");
                Matcher matcher = pattern.matcher(userAgent);
                if (matcher.find()) {
                    return "Google Chrome " + matcher.group(1);
                }
                return "Google Chrome";
            } else if (userAgent.contains("Safari") && !userAgent.contains("Chrome")) {
                // 获取 Apple Safari 版本
                Pattern pattern = Pattern.compile("Version/(\\d+\\.\\d+)");
                Matcher matcher = pattern.matcher(userAgent);
                if (matcher.find()) {
                    return "Apple Safari " + matcher.group(1);
                }
                return "Apple Safari";
            } else if (userAgent.contains("Opera") || userAgent.contains("OPR")) {
                // 获取 Opera 版本
                Pattern pattern = Pattern.compile("(?:Opera|OPR)/(\\d+\\.\\d+)");
                Matcher matcher = pattern.matcher(userAgent);
                if (matcher.find()) {
                    return "Opera " + matcher.group(1);
                }
                return "Opera";
            } else if (userAgent.contains("Trident") || userAgent.contains("NET CLR")) {
                return "Internet Explorer";
            } else if (userAgent.contains("UCBrowser")) {
                // 获取 UC Browser 版本
                Pattern pattern = Pattern.compile("UCBrowser/(\\d+\\.\\d+)");
                Matcher matcher = pattern.matcher(userAgent);
                if (matcher.find()) {
                    return "UC Browser " + matcher.group(1);
                }
                return "UC Browser";
            } else if (userAgent.contains("Firefox") && userAgent.contains("Mobile")) {
                return "Firefox Mobile";
            } else if (userAgent.contains("Android")) {
                return "Android Browser";
            } else {
                return "Unknown";
            }
        }
        return "Unknown";
    }
}
