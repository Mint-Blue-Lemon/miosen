package com.eighteenChen.service.social;

import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.AuthEntity.vo.SocialCallbackResultVO;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.Constants;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class SocialStateService {

    public static final String PURPOSE_LOGIN = "LOGIN";
    public static final String PURPOSE_BIND = "BIND";

    private final RedisUtils redisUtils;

    public SocialStateService(RedisUtils redisUtils) {
        this.redisUtils = redisUtils;
    }

    public String createState(String providerType, String clientType, Long tenantId) {
        return createState(providerType, clientType, tenantId, PURPOSE_LOGIN, null);
    }

    public String createBindingState(String providerType, String clientType, Long tenantId, Long userId) {
        return createState(providerType, clientType, tenantId, PURPOSE_BIND, userId);
    }

    private String createState(String providerType, String clientType, Long tenantId,
                               String purpose, Long userId) {
        String state = UUID.randomUUID().toString().replace("-", "");
        JSONObject json = new JSONObject();
        json.put("providerType", providerType);
        json.put("clientType", clientType);
        json.put("tenantId", tenantId);
        json.put("purpose", purpose);
        json.put("userId", userId);
        redisUtils.setEx(RedisKeys.socialState(state), json.toJSONString(), 10, TimeUnit.MINUTES);
        return state;
    }

    public SocialLoginContext validateAndConsumeState(String providerType, String state) {
        String value = redisUtils.getAndDelete(RedisKeys.socialState(state));
        if (value == null) {
            throw new UnauthorizedException(Constants.CODE_1005, "state 无效或已过期");
        }
        JSONObject json = JSONObject.parseObject(value);
        String storedProviderType = json.getString("providerType");
        String clientType = json.getString("clientType");
        if (!providerType.equalsIgnoreCase(storedProviderType)) {
            throw new UnauthorizedException(Constants.CODE_1005, "state 与 provider 不匹配");
        }
        String purpose = json.getString("purpose");
        return new SocialLoginContext(clientType, json.getLong("tenantId"),
                purpose == null ? PURPOSE_LOGIN : purpose, json.getLong("userId"));
    }

    public String createLoginTicket(SocialCallbackResultVO result, String device, String ip) {
        String ticket = UUID.randomUUID().toString().replace("-", "");
        JSONObject value = new JSONObject();
        value.put("login", result);
        value.put("device", device);
        value.put("ip", ip);
        redisUtils.setEx(RedisKeys.socialLoginTicket(ticket), value.toJSONString(), 60, TimeUnit.SECONDS);
        return ticket;
    }

    public SocialCallbackResultVO exchangeLoginTicket(String ticket, String device, String ip) {
        String value = ticket != null && ticket.matches("[0-9a-f]{32}")
                ? redisUtils.getAndDelete(RedisKeys.socialLoginTicket(ticket)) : null;
        if (value != null) {
            JSONObject stored = JSONObject.parseObject(value);
            if (Objects.equals(device, stored.getString("device")) && Objects.equals(ip, stored.getString("ip"))) {
                return stored.getObject("login", SocialCallbackResultVO.class);
            }
        }
        throw new UnauthorizedException(Constants.CODE_1005, "登录凭证无效或已过期，请重新授权");
    }

    public String createBindToken(String providerType, String clientType, Long tenantId, SocialUserProfile profile) {
        String bindToken = UUID.randomUUID().toString().replace("-", "");
        JSONObject json = new JSONObject();
        json.put("providerType", providerType);
        json.put("clientType", clientType);
        json.put("tenantId", tenantId);
        json.put("providerUserId", profile.getProviderUserId());
        json.put("unionId", profile.getUnionId());
        json.put("openId", profile.getOpenId());
        json.put("nickname", profile.getNickname());
        json.put("avatarUrl", profile.getAvatarUrl());
        json.put("email", profile.getEmail());
        json.put("mobile", profile.getMobile());
        json.put("rawProfileJson", profile.getRawProfileJson());
        redisUtils.setEx(RedisKeys.socialBindToken(bindToken), json.toJSONString(), 10, TimeUnit.MINUTES);
        return bindToken;
    }

    public SocialBindContext inspectBindToken(String bindToken) {
        String value = redisUtils.get(RedisKeys.socialBindToken(bindToken));
        if (value == null) {
            throw new UnauthorizedException(Constants.CODE_1005, "绑定令牌无效或已过期");
        }
        JSONObject json = JSONObject.parseObject(value);
        SocialUserProfile profile = new SocialUserProfile();
        profile.setProviderType(json.getString("providerType"));
        profile.setProviderUserId(json.getString("providerUserId"));
        profile.setUnionId(json.getString("unionId"));
        profile.setOpenId(json.getString("openId"));
        profile.setNickname(json.getString("nickname"));
        profile.setAvatarUrl(json.getString("avatarUrl"));
        profile.setEmail(json.getString("email"));
        profile.setMobile(json.getString("mobile"));
        profile.setRawProfileJson(json.getString("rawProfileJson"));
        return new SocialBindContext(json.getString("clientType"), json.getLong("tenantId"), profile);
    }

    public SocialBindContext lockBindToken(String bindToken) {
        Boolean locked = redisUtils.setIfAbsent(
                RedisKeys.socialBindLock(bindToken), "1", 2, TimeUnit.MINUTES);
        if (!Boolean.TRUE.equals(locked)) {
            throw new UnauthorizedException(Constants.CODE_1005, "该第三方登录正在处理中，请勿重复提交");
        }
        try {
            return inspectBindToken(bindToken);
        } catch (RuntimeException ex) {
            releaseBindToken(bindToken);
            throw ex;
        }
    }

    public void consumeBindToken(String bindToken) {
        redisUtils.delete(RedisKeys.socialBindToken(bindToken));
        redisUtils.delete(RedisKeys.socialBindLock(bindToken));
    }

    public void releaseBindToken(String bindToken) {
        redisUtils.delete(RedisKeys.socialBindLock(bindToken));
    }

    public record SocialLoginContext(String clientType, Long tenantId, String purpose, Long userId) {

        public boolean isBinding() {
            return PURPOSE_BIND.equalsIgnoreCase(purpose);
        }
    }

    public record SocialBindContext(String clientType, Long tenantId, SocialUserProfile profile) {
    }
}
