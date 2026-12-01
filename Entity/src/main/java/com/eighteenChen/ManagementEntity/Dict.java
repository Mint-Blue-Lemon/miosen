package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import com.eighteenChen.BaseEntity;

/**
 * 图标图标实体类
 */
@TableName("sys_dict")
@Data
public class Dict extends BaseEntity<Dict> {
    private String name;
    @TableField("`value`")
    private String value;
    @TableField("`type`")
    private String type;
}
