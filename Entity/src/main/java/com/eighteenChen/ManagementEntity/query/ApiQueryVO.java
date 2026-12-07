package com.eighteenChen.ManagementEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ApiQueryVO extends PageParam {
    private String path;
    private String httpMethod;
    private String serviceName;
    private String apiVersion;
    private Integer isDeprecated;
    private String changeType;
}
