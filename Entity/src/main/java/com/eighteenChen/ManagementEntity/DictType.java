package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 字典类型实体
 */
@Data
@TableName("sys_dict_type")
public class DictType extends BaseEntity<DictType> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 字典名称 */
    private String name;

    /** 字典类型（唯一标识） */
    @TableField("`type`")
    private String type;

    /** 数据类型（L平级列表 T树形结构） */
    private String dataType;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 备注 */
    private String remark;
}
