package com.eighteenChen.Common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 文件引用登记（平台级表，按租户隔离不适用）。
 *
 * <p>{@code ref_table + ref_id} 指向业务记录本身已带租户信息，本表只服务
 * 文件引用计数与垃圾回收，不对外暴露查询接口，因此不继承 BaseEntity、不加 tenant_id。</p>
 */
@Data
@TableName("sys_file_reference")
public class FileReference {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文件ID → sys_file.id */
    private Integer fileId;

    /** 文件URL */
    private String fileUrl;

    /** 引用表名（如 sys_user, biz_article） */
    private String refTable;

    /** 引用记录ID */
    private Long refId;

    /** 引用字段名（如 avatar, cover） */
    private String refField;

    private Date createTime;
}
