package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 字典数据实体
 */
@Data
@TableName("sys_dict_data")
public class DictData extends BaseEntity<DictData> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 字典类型（关联 sys_dict_type.type） */
    @TableField("`type`")
    private String type;

    /** 字典标签 */
    private String label;

    /** 字典键值 */
    @TableField("`value`")
    private String value;

    /** 父节点ID（树形时使用） */
    private Long parentId;

    /** 显示顺序 */
    private Integer orderNum;

    /** 样式属性 */
    private String cssClass;

    /** 表格回显样式（success/warning/danger/info） */
    private String listClass;

    /** 是否默认（Y是 N否） */
    private String isDefault;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 备注 */
    private String remark;
}
