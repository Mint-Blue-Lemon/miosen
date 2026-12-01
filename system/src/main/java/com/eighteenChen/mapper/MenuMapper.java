package com.eighteenChen.mapper;

import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author
 * @since
 */
@Mapper
public interface MenuMapper extends BaseMapperX<Menu> {

    default List<Menu> selectList(String name) {
        return selectList(new LambdaQueryWrapperX<Menu>()
                .eq(Menu::getIsDeleted, 0)
                .likeIfPresent(Menu::getName, name)
                .orderByAsc(Menu::getSortNum));
    }

    default List<Menu> selectByIdsWithPerms(List<Long> menuIds) {
        return selectList(new LambdaQueryWrapperX<Menu>()
                .in(Menu::getId, menuIds)
                .isNotNull(Menu::getPerms)
                .ne(Menu::getPerms, "")
                .eq(Menu::getStatus, 0)
                .eq(Menu::getIsDeleted, 0));
    }
}
