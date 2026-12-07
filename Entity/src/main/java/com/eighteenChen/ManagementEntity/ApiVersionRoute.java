package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 运行版本的定义快照；权限与菜单始终归属 apiId 指向的逻辑接口。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_api_version")
public class ApiVersionRoute extends Api {
    private Long apiId;
}
