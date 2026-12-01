package com.eighteenChen.service.impl;

import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.mapper.MenuMapper;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuServiceImplTest {

    private MenuMapper menuMapper;
    private MenuServiceImpl menuService;

    @BeforeEach
    void setUp() {
        menuMapper = mock(MenuMapper.class);
        menuService = new TestMenuService(mock(RedisUtils.class), mock(MenuCacheInvalidator.class), menuMapper);
        when(menuMapper.selectCount(any())).thenReturn(0L);
    }

    @Test
    void rejectsButtonNodeWithPageComponent() {
        Menu menu = menu("F");
        menu.setPagePath("system/tenant/index");

        assertThatThrownBy(() -> menuService.validateMenuStructure(menu))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("\u6309\u94ae\u8282\u70b9");
    }

    @Test
    void rejectsButtonNodeThatStillHasChildren() {
        Menu menu = menu("F");
        menu.setId(541);
        when(menuMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> menuService.validateMenuStructure(menu))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("\u5b50\u8282\u70b9");
    }

    @Test
    void acceptsPageMenuWithNavigationChildren() {
        Menu menu = pageMenu();
        menu.setId(540);
        when(menuMapper.selectCount(any())).thenReturn(1L);

        assertThatCode(() -> menuService.validateMenuStructure(menu)).doesNotThrowAnyException();
    }

    @Test
    void acceptsPageMenuWithOnlyButtonChildren() {
        Menu menu = pageMenu();
        menu.setId(541);

        assertThatCode(() -> menuService.validateMenuStructure(menu)).doesNotThrowAnyException();
    }

    @Test
    void acceptsRootMenuWithZeroParentId() {
        Menu menu = pageMenu();
        menu.setPid(0);

        assertThatCode(() -> menuService.validateMenuStructure(menu)).doesNotThrowAnyException();
    }

    @Test
    void acceptsParentChainEndingAtZeroRoot() {
        Menu directParent = menu("C");
        directParent.setId(541);
        directParent.setPid(540);
        Menu rootParent = menu("C");
        rootParent.setId(540);
        rootParent.setPid(0);
        when(menuMapper.selectById(541)).thenReturn(directParent);
        when(menuMapper.selectById(540)).thenReturn(rootParent);

        Menu menu = pageMenu();
        menu.setPid(541);

        assertThatCode(() -> menuService.validateMenuStructure(menu)).doesNotThrowAnyException();
    }

    @Test
    void rejectsButtonAsParentMenu() {
        Menu parent = menu("F");
        parent.setId(5411);
        when(menuMapper.selectById(anyInt())).thenReturn(parent);

        Menu menu = pageMenu();
        menu.setPid(5411);

        assertThatThrownBy(() -> menuService.validateMenuStructure(menu))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("\u4e0a\u7ea7\u83dc\u5355");
    }

    @Test
    void acceptsNavigationMenuBelowPageMenu() {
        Menu parent = menu("C");
        parent.setId(541);
        when(menuMapper.selectById(anyInt())).thenReturn(parent);

        Menu menu = pageMenu();
        menu.setPid(541);

        assertThatCode(() -> menuService.validateMenuStructure(menu)).doesNotThrowAnyException();
    }

    @Test
    void acceptsButtonBelowPageMenu() {
        Menu parent = menu("C");
        parent.setId(541);
        when(menuMapper.selectById(anyInt())).thenReturn(parent);

        Menu button = menu("f");
        button.setPid(541);

        assertThatCode(() -> menuService.validateMenuStructure(button)).doesNotThrowAnyException();
        assertThat(button.getMenuType()).isEqualTo("F");
    }

    private static Menu pageMenu() {
        Menu menu = menu("C");
        menu.setPath("/tenant-management");
        menu.setPagePath("system/tenant/index");
        return menu;
    }

    private static Menu menu(String menuType) {
        Menu menu = new Menu();
        menu.setMenuType(menuType);
        menu.setIsDeleted(0);
        return menu;
    }

    private static final class TestMenuService extends MenuServiceImpl {
        private TestMenuService(RedisUtils redisUtils, MenuCacheInvalidator menuCacheInvalidator,
                                MenuMapper menuMapper) {
            super(redisUtils, menuCacheInvalidator);
            this.baseMapper = menuMapper;
        }
    }
}
