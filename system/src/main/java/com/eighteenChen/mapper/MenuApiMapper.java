package com.eighteenChen.mapper;

import com.eighteenChen.ManagementEntity.MenuApi;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MenuApiMapper extends BaseMapperX<MenuApi> {

    /**
     * 逻辑删除的关联仍受唯一索引约束，重新授权时必须恢复原记录，不能再次插入。
     */
    @Insert("""
            INSERT INTO sys_menu_api (menu_id, api_id, version, create_time, update_time, is_deleted)
            VALUES (#{menuId}, #{apiId}, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
            ON DUPLICATE KEY UPDATE
                is_deleted = 0,
                update_time = CURRENT_TIMESTAMP
            """)
    int activateMenuApi(@Param("menuId") Long menuId,
                        @Param("apiId") Long apiId);

    default long countByMenuIdAndApiId(Long menuId, Long apiId) {
        return this.selectCount(new LambdaQueryWrapperX<MenuApi>()
                .eq(MenuApi::getMenuId, menuId)
                .eq(MenuApi::getApiId, apiId));
    }

    default List<MenuApi> selectByMenuId(Long menuId) {
        return this.selectList(new LambdaQueryWrapperX<MenuApi>()
                .eq(MenuApi::getMenuId, menuId));
    }

    default int deleteByMenuIdAndApiIds(Long menuId, List<Long> apiIds) {
        return this.delete(new LambdaQueryWrapperX<MenuApi>()
                .eq(MenuApi::getMenuId, menuId)
                .in(MenuApi::getApiId, apiIds));
    }
}
