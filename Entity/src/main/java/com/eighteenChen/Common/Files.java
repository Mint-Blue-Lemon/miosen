package com.eighteenChen.Common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import com.eighteenChen.BaseEntity;

@Data
@TableName("sys_file")
public class Files extends BaseEntity<Files> {

    @TableId(type = IdType.AUTO)
    private Integer id;
    private String name;
    @TableField("`type`")
    private String type;
    private Long size;
    private String url;
    private String md5;
    private Boolean isDelete;
    private Boolean enable;
    /** 引用计数 */
    private Integer refCount;
    /** 存储配置ID → sys_upload_config.id */
    private Long storageConfigId;

}
