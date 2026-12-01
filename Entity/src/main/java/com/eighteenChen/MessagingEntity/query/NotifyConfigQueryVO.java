package com.eighteenChen.MessagingEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class NotifyConfigQueryVO extends PageParam {
    private String name;
    private String bizType;
}
