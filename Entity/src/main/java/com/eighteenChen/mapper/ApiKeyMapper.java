package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.eighteenChen.AuthEntity.ApiKey;

@Mapper
public interface ApiKeyMapper extends BaseMapper<ApiKey> {
}
