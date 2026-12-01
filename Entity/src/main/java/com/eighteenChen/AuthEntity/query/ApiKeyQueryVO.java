package com.eighteenChen.AuthEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ApiKeyQueryVO extends PageParam {
    private String keyName;
    private Integer status;
}
