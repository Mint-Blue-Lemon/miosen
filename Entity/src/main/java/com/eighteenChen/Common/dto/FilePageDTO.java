package com.eighteenChen.Common.dto;

import lombok.Data;

import java.util.Date;

@Data
public class FilePageDTO {
    private Integer id;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String url;
    private String md5;
    private Boolean isDelete;
    private Integer isDeleted;
    private Boolean enable;
    private Integer refCount;
    private Long storageConfigId;
    private Long version;
    private Long createBy;
    private Date createTime;
    private Long updateBy;
    private Date updateTime;
    private String remark;
}
