package com.eighteenChen.mapper;

import com.eighteenChen.ManagementEntity.Config;
import com.eighteenChen.ManagementEntity.query.ConfigQueryVO;
import com.eighteenChen.framework.common.pojo.PageResult;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统配置Mapper
 */
@Mapper
public interface ConfigMapper extends BaseMapperX<Config> {

    default PageResult<Config> selectPage(ConfigQueryVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<Config>()
                .likeIfPresent(Config::getName, reqVO.getName())
                .orderByDesc(Config::getId));
    }

    default Config selectActiveByKey(String key) {
        return selectOne(new LambdaQueryWrapperX<Config>()
                .eq(Config::getKey, key)
                .eq(Config::getStatus, 0));
    }

    default Config selectByKey(String key) {
        return selectOne(new LambdaQueryWrapperX<Config>()
                .eq(Config::getKey, key));
    }
}
