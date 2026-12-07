package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eighteenChen.ManagementEntity.Api;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ApiMapper extends BaseMapper<Api> {

    @Select("SELECT DISTINCT menu_id FROM sys_menu_api WHERE api_id=#{apiId} AND is_deleted=0")
    List<Long> findMenuIdsByApiId(@Param("apiId") Long apiId);

    @Select("SELECT m.id, m.name FROM sys_menu m JOIN sys_menu_api ma ON ma.menu_id=m.id " +
            "WHERE ma.api_id=#{apiId} AND ma.is_deleted=0 AND m.is_deleted=0 ORDER BY m.id")
    List<java.util.Map<String, Object>> findLinkedMenus(@Param("apiId") Long apiId);

    @Select("SELECT DISTINCT ma.menu_id FROM sys_menu_api ma " +
            "JOIN sys_api a ON ma.api_id = a.id AND a.is_deleted = '0' " +
            "WHERE a.service_name = #{serviceName} AND a.http_method = #{method} AND a.path = #{path} AND a.status = 0 AND ma.is_deleted = '0'")
    List<Long> findMenuIdsByMethodAndPath(@Param("serviceName") String serviceName, @Param("method") String method, @Param("path") String path);

}
