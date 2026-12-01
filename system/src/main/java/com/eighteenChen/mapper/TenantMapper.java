package com.eighteenChen.mapper;

import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.query.TenantQueryVO;
import com.eighteenChen.framework.common.pojo.PageResult;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TenantMapper extends BaseMapperX<Tenant> {

    default PageResult<Tenant> selectPage(TenantQueryVO query) {
        return selectPage(query, new LambdaQueryWrapperX<Tenant>()
                .likeIfPresent(Tenant::getTenantCode, query.getTenantCode())
                .likeIfPresent(Tenant::getName, query.getName())
                .eqIfPresent(Tenant::getStatus, query.getStatus())
                .orderByDesc(Tenant::getId));
    }
}
