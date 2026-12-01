package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 系统配置实体
 */
@Data
@TableName("sys_config")
public class Config extends BaseEntity<Config> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 配置名称 */
    private String name;

    /** 配置键 */
    @TableField("`key`")
    private String key;

    /** 配置值 */
    @TableField("`value`")
    private String value;

    /** 配置类型（S系统 B业务） */
    @TableField("`type`")
    private String type;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 备注 */
    private String remark;
}
