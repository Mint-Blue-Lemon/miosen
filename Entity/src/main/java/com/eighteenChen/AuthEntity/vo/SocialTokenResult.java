package com.eighteenChen.AuthEntity.vo;

import lombok.Data;

@Data
public class SocialTokenResult {

    private String accessToken;

    private String refreshToken;

    private Long expiresIn;

    private String tokenType;

    private String scope;

    private String rawResponse;
}
