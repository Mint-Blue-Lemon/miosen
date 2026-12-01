package com.eighteenChen.framework.common.util.web;

import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.framework.web.device.Device;
import org.springframework.stereotype.Component;

@Slf4j
public class DeviceUtil {

    public static String getDevice(Device device){
        if (device.isMobile()) {
            log.info("请求来源设备是手机");
            return "手机";
        } else if (device.isTablet()) {
            log.info("请求来源设备是平板");
            return "平板";
        } else if(device.isNormal()){
            log.info("请求来源设备是PC");
            return "PC";
        }else {
            log.info("请求来源设备是其它");
            return "其他";
        }
    }
}
