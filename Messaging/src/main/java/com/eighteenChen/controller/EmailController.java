package com.eighteenChen.controller;

import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.Notice;
import com.eighteenChen.framework.common.exception.ExternalServiceException;
import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.service.EmailService;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@RestController
@RequestMapping("email/code")
@Slf4j
@RequiresInternalService
public class EmailController {

    private static final SecureRandom CODE_RANDOM = new SecureRandom();

    @Resource
    private EmailService emailService;

    EmailController(){
        log.info("邮箱验证码服务加载");
    }
    @Resource
    private RedisUtils redisUtils;


    /**
     * 普通邮箱验证码
     * @param email 邮箱地址
     * @param username 用户名
     * @return 操作结果
     */
    @GetMapping("activation/{username}/{email}")
    public Result PathEmailNotice( @PathVariable String username,@PathVariable String email) {
        if ((email != null) && (!email.isEmpty()) && Pattern.matches("^[a-zA-Z0-9_.-]+@[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)*\\.[a-zA-Z0-9]{2,6}$", email)) {
            long expire = redisUtils.getExpire(username+":email:code:" + email);
            if (expire>=238) {//小于4分钟
                throw new RateLimitException(Constants.CODE_1000, "距离上次发送时间小于1分钟");
            }
            String verifyCode = String.valueOf(CODE_RANDOM.nextInt(900000) + 100000);
            Notice notice = new Notice();
            // 主题
            notice.setTitle("Miosen Core 验证码");
            notice.setContent("【Miosen Core】验证码为 " + verifyCode);
            boolean sending = emailService.emailUserNotice(notice,email);
            if(sending){
                redisUtils.setEx(username+":email:code:"+email, verifyCode, 60, TimeUnit.MINUTES);
                return Result.success();
            }
            else {
                throw new ExternalServiceException("邮箱", "验证码发送失败");
            }
        }
        throw new ValidationException(Constants.CODE_701, "邮箱格式有误");

    }


    /**
     * 用户注册
     * @param email 邮箱
     * @param username 用户名
     * @return 操作结果
     */
    @GetMapping("generate/{username}/{email}")
    public Result SendingPhoneCode(@PathVariable String email, @PathVariable String username) {
        if ((email != null) && (!email.isEmpty()) && Pattern.matches("^[a-zA-Z0-9_.-]+@[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)*\\.[a-zA-Z0-9]{2,6}$", email)) {
            long expire = redisUtils.getExpire(username+":email:code:" + email);
            if (expire>=238) {//小于4分钟
                throw new RateLimitException(Constants.CODE_1000, "距离上次发送时间小于1分钟");
            }
            String verifyCode = String.valueOf(CODE_RANDOM.nextInt(900000) + 100000);
            Notice notice = new Notice();
            // 主题
            notice.setTitle("Miosen Core 验证码");
            notice.setContent("【Miosen Core】验证码为 " + verifyCode);
            boolean sending = emailService.emailUserNotice(notice, email);
            if(sending){
                redisUtils.setEx(username+":email:code:"+email, verifyCode, 60, TimeUnit.MINUTES);
                return Result.success();
            }
            else {
                throw new ExternalServiceException("邮箱", "验证码发送失败");
            }
        }
        throw new ValidationException(Constants.CODE_701, "邮箱格式有误");

    }

    // 验证码校验逻辑
    @GetMapping("checking/{username}/{email}/{value}")
    public String GetPhoneCode(@PathVariable String username, @PathVariable String email,@PathVariable String value){
        String s = redisUtils.get(username+":email:code:"+email);
        if (s==null) {
            return "该验证码不存在或已失效";
        }
        if (s.equals(value)) {
            redisUtils.delete(username+":email:code:"+email);
            return "true";
        }
        else {
            return "验证码不正确";
        }

    }

}
