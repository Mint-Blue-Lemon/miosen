package com.eighteenChen.MessagingEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class NotifyConfigSaveDTO {
    private Long id;
    @NotBlank(message = "通知编码不能为空")
    private String code;
    @NotBlank(message = "通知名称不能为空")
    private String name;
    private String bizType;
    private Integer status;
    private String remark;
    private Long version;
}
