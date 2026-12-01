package com.eighteenChen;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 邮箱业务实体类
 */
@Data
public class Notice {

    @JsonProperty("邮箱主题")
    private String title;

    @JsonProperty("邮箱内容")
    private String content;

}
