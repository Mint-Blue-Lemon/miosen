package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.LogEntity.OperLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 各业务服务共用的操作日志 Mapper。
 */
@Mapper
public interface OperLogMapper extends BaseMapperX<OperLog> {
}
