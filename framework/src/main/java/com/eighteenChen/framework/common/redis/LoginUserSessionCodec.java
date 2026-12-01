package com.eighteenChen.framework.common.redis;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.LoginUser;
import org.springframework.util.StringUtils;

import java.util.Map;

/**
 * Stable JSON codec for the shared {@link LoginUser} Redis session.
 *
 * <p>The session is written by the auth service and read by the gateway and
 * business services. Keeping the field filtering and legacy date normalization
 * in one place prevents one service from overwriting a complete login session
 * with a partial user object, and avoids Fastjson2 failing on legacy
 * locale-formatted dates.</p>
 */
public final class LoginUserSessionCodec {

    private static final String[] VOLATILE_FIELDS = {
            "password", "code", "createTime", "updateTime"
    };

    private LoginUserSessionCodec() {
    }

    public static String encode(LoginUser loginUser) {
        if (loginUser == null) {
            return null;
        }
        JSONObject jsonObject = (JSONObject) JSON.toJSON(loginUser);
        removeVolatileFields(jsonObject);
        return jsonObject.toJSONString();
    }

    public static LoginUser decode(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        String normalized = json
                .replace('\u202f', ' ')
                .replace('\u00a0', ' ');
        JSONObject jsonObject = JSON.parseObject(normalized);
        removeVolatileFields(jsonObject);
        return jsonObject.toJavaObject(LoginUser.class);
    }

    private static void removeVolatileFields(JSONObject jsonObject) {
        if (jsonObject == null || jsonObject.isEmpty()) {
            return;
        }
        for (String field : VOLATILE_FIELDS) {
            jsonObject.remove(field);
        }
        for (Map.Entry<String, Object> entry : jsonObject.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof JSONObject nested) {
                removeVolatileFields(nested);
            } else if (value instanceof Iterable<?> iterable) {
                for (Object item : iterable) {
                    if (item instanceof JSONObject nested) {
                        removeVolatileFields(nested);
                    }
                }
            }
        }
    }
}
