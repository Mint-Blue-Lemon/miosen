package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.LogEntity.OperLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作日志Mapper
 */
@Mapper
public interface OperLogMapper extends BaseMapperX<OperLog> {
}
