package com.eighteenChen.LogEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class OperLogQueryVO extends PageParam {
    private String title;
    private String operName;
    private Integer status;
}
