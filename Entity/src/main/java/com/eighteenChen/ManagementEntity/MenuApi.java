package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 菜单-接口关联实体
 */
@Data
@TableName("sys_menu_api")
public class MenuApi extends BaseEntity<MenuApi> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 菜单ID(sys_menu.id) */
    private Long menuId;

    /** 接口ID(sys_api.id) */
    private Long apiId;
}
