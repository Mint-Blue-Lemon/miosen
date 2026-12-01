package com.eighteenChen.enums;

/**
 * 性别枚举
 * @author eighteenChen
 * @since 2024
 */
public enum Gender {
    /**
     * 男性
     */
    MALE("MALE", "男"),

    /**
     * 女性
     */
    FEMALE("FEMALE", "女"),

    /**
     * 其他
     */
    OTHER("OTHER", "其他");

    private final String code;
    private final String description;

    Gender(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 根据code获取枚举
     */
    public static Gender getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (Gender gender : Gender.values()) {
            if (gender.getCode().equalsIgnoreCase(code)) {
                return gender;
            }
        }
        return null;
    }

    /**
     * 根据中文描述获取枚举
     */
    public static Gender getByDescription(String description) {
        if (description == null) {
            return null;
        }
        for (Gender gender : Gender.values()) {
            if (gender.getDescription().equals(description)) {
                return gender;
            }
        }
        // 兼容旧数据
        if ("男".equals(description) || "男性".equals(description)) {
            return MALE;
        }
        if ("女".equals(description) || "女性".equals(description)) {
            return FEMALE;
        }
        return OTHER;
    }
}
