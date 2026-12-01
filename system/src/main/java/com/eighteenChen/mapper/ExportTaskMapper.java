package com.eighteenChen.mapper;

import com.eighteenChen.ManagementEntity.ExportTask;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ExportTaskMapper extends BaseMapperX<ExportTask> {

    default List<ExportTask> selectList(Long userId, int limit) {
        return selectList(new LambdaQueryWrapperX<ExportTask>()
                .eq(ExportTask::getUserId, userId)
                .eq(ExportTask::getIsDeleted, 0)
                .orderByDesc(ExportTask::getCreateTime)
                .last("LIMIT " + limit));
    }
}
