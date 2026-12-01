package com.eighteenChen.MessagingEntity.dto;

import lombok.Data;

@Data
public class NotifyConfigVarSaveDTO {
    private Long id;
    private Long configId;
    private String varName;
    private String varCode;
    private String dataType;
    private String exampleValue;
    private Integer required;
    private Integer sortOrder;
    private String remark;
    private Long version;
}
