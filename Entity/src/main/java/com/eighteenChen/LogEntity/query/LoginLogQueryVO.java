package com.eighteenChen.LogEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class LoginLogQueryVO extends PageParam {
    private String username;
    private String ipaddr;
}
