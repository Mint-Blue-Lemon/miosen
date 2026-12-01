//package com.eighteenChen.scheduling;
//
//import lombok.extern.slf4j.Slf4j;
//import com.eighteenChen.framework.common.redis.RedisUtils;
//import org.springframework.scheduling.annotation.EnableScheduling;
//import org.springframework.scheduling.annotation.Scheduled;
//import org.springframework.stereotype.Component;
//
//import jakarta.annotation.Resource;
//
///**
// * 图片定时器
// */
//@Component
//@EnableScheduling
//@Slf4j
//public class KaptchaScheduling {
//
//    KaptchaScheduling(){
//        log.info("图片验证码定时任务开启");
//    }
//
//    @Resource
//    RedisUtils redisUtils;
//
//    /**
//     * 定时1小时删除图片验证码缓存
//     */
//    @Scheduled(fixedDelay = 60*60*1000 ,initialDelay = 60*60*1000)
//    public void KaptchaDel(){
//        redisUtils.delete("verifyCode");
//        log.info("已删除图片验证码缓存");
//    }
//}
