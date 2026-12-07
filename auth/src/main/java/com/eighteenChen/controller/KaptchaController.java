package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import cn.hutool.captcha.LineCaptcha;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.web.aspect.DeviceAspect;
import com.eighteenChen.framework.web.aspect.IpAspect;
import com.eighteenChen.framework.common.response.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.imageio.ImageIO;
import jakarta.servlet.http.HttpServletResponse;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;

/**
 * 图片验证码
 * @author CMS
 */
@RestController
@RequestMapping("image")
@Tag(name = "图形验证码")
public class KaptchaController {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 5;

    private final RedisUtils redisUtils;

    public KaptchaController(RedisUtils redisUtils) {
        this.redisUtils = redisUtils;
    }

    /**
     * 获取图片验证码
     * @param response HTTP 响应对象
     * @throws IOException 图片输出异常
     */
    @Operation(summary = "获取图形验证码（兼容入口）")
    @GetMapping("kaptcha")
    public void defaultKaptcha(HttpServletResponse response) throws IOException {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        String verifyCode = code.toString();
        BufferedImage challenge = (BufferedImage) new LineCaptcha(150, 40, CODE_LENGTH, 12).createImage(verifyCode);
        ByteArrayOutputStream image = new ByteArrayOutputStream();
        if (!ImageIO.write(challenge, "jpg", image)) {
            throw new IOException("JPEG encoder unavailable");
        }
        redisUtils.setEx(RedisKeys.codeImg(IpAspect.getIp(), DeviceAspect.getDevice()), verifyCode, 10, TimeUnit.MINUTES);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setContentType("image/jpeg");
        image.writeTo(response.getOutputStream());
    }

    @Operation(summary = "校验图形验证码（兼容入口）")
    @GetMapping("{code}")
    public Result ifCode(@PathVariable String code) {
        String imgKey = RedisKeys.codeImg(IpAspect.getIp(), DeviceAspect.getDevice());
        return Result.success(code.equals(redisUtils.getAndDelete(imgKey)));
    }
}
