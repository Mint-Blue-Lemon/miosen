package com.eighteenChen.UserEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class MenuQueryVO extends PageParam {
    private String name;
}
