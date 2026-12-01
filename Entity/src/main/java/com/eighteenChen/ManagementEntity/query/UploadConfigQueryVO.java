package com.eighteenChen.ManagementEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class UploadConfigQueryVO extends PageParam {
    private String name;
}
