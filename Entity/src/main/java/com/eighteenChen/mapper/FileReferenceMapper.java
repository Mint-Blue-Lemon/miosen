package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eighteenChen.Common.FileReference;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface FileReferenceMapper extends BaseMapper<FileReference> {

    @Select("SELECT ref_table AS refTable, ref_id AS refId, ref_field AS refField, file_url AS fileUrl " +
            "FROM sys_file_reference WHERE file_id = #{fileId}")
    List<Map<String, Object>> selectReferencesByFileId(@Param("fileId") Integer fileId);

    @Select("UPDATE sys_file SET ref_count = ref_count + 1 WHERE id = #{fileId}")
    int incrementRefCount(@Param("fileId") Integer fileId);

    @Select("UPDATE sys_file SET ref_count = GREATEST(ref_count - 1, 0) WHERE id = #{fileId}")
    int decrementRefCount(@Param("fileId") Integer fileId);

    @Select("SELECT id FROM sys_file WHERE url = #{url} AND is_delete = 0 AND is_deleted = 0 LIMIT 1")
    Integer selectFileIdByUrl(@Param("url") String url);

    /**
     * 根据表名和ID查询单行（用于 Interceptor 获取旧实体的文件URL）
     * 注意：此方法通过原生SQL查询，返回 Map
     */
    @Select("SELECT * FROM ${tableName} WHERE id = #{id} AND (is_deleted IS NULL OR is_deleted = 0) LIMIT 1")
    Map<String, Object> selectEntityById(@Param("tableName") String tableName, @Param("id") Long id);
}
