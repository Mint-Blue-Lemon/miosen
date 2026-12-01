package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.MessagingEntity.NotifyConfigVar;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface NotifyConfigVarMapper extends BaseMapperX<NotifyConfigVar> {

    default List<NotifyConfigVar> selectByConfigId(Long configId) {
        return selectList(new LambdaQueryWrapperX<NotifyConfigVar>()
                .eq(NotifyConfigVar::getConfigId, configId)
                .orderByAsc(NotifyConfigVar::getSortOrder));
    }
}
