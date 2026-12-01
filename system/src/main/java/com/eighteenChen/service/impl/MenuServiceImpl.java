package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.mapper.MenuMapper;
import com.eighteenChen.service.IMenuService;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author
 * @since
 */
@Service
public class MenuServiceImpl extends ServiceImpl<MenuMapper, Menu> implements IMenuService {

    private final RedisUtils redisUtils;
    private final MenuCacheInvalidator menuCacheInvalidator;
    public MenuServiceImpl(RedisUtils redisUtils, MenuCacheInvalidator menuCacheInvalidator) {
        this.redisUtils = redisUtils;
        this.menuCacheInvalidator = menuCacheInvalidator;
    }

    @Override
    public List<Menu> findMenus(String name) {
        // 带名称查询不能复用全量树缓存，否则查询条件会被静默忽略。
        if (StrUtil.isNotBlank(name)) {
            return buildTree(baseMapper.selectList(name), null);
        }

        List<Menu> cachedTree = readCachedTree();
        if (cachedTree != null) {
            return cachedTree;
        }
        synchronized (this) {
            cachedTree = readCachedTree();
            if (cachedTree != null) {
                return cachedTree;
            }
            List<Menu> tree = buildTree(baseMapper.selectList(name), null);
            redisUtils.setEx(RedisKeys.SYS_MENU, JSONObject.toJSONString(tree), 30, TimeUnit.MINUTES);
            return tree;
        }
    }

    private List<Menu> readCachedTree() {
        if (!redisUtils.hasKey(RedisKeys.SYS_MENU)) {
            return null;
        }
        return JSON.parseArray(redisUtils.get(RedisKeys.SYS_MENU), Menu.class);
    }

    /**
     * 递归构建菜单树（支持任意层级）
     */
    private List<Menu> buildTree(List<Menu> allMenus, Integer parentId) {
        return allMenus.stream()
                // 顶级菜单历史数据用 pid=NULL，接口新增时常见 pid=0，两种都要作为根节点，
                // 否则通过接口新建的顶级菜单不会出现在菜单树里（看起来像“入口丢失”）。
                .filter(m -> parentId == null
                        ? m.getPid() == null || m.getPid() == 0
                        : parentId.equals(m.getPid()))
                .peek(m -> m.setChildren(buildTree(allMenus, m.getId())))
                .collect(Collectors.toList());
    }

    @Override
    public boolean saveOrUpdate(Menu entity) {
        validateMenuStructure(entity);
        boolean result = super.saveOrUpdate(entity);
        if (result) {
            menuCacheInvalidator.invalidateAllAfterCommit();
        }
        return result;
    }

    void validateMenuStructure(Menu menu) {
        String menuType = StrUtil.trim(menu.getMenuType());
        if (menuType != null) {
            menuType = menuType.toUpperCase(Locale.ROOT);
        }
        if (!"M".equals(menuType) && !"C".equals(menuType) && !"F".equals(menuType)) {
            throw new ValidationException("\u83dc\u5355\u7c7b\u578b\u53ea\u80fd\u662f M\u3001C \u6216 F");
        }
        menu.setMenuType(menuType);

        validateParent(menu);

        if ("F".equals(menuType)) {
            if (StrUtil.isNotBlank(menu.getPath()) || StrUtil.isNotBlank(menu.getPagePath())) {
                throw new ValidationException("\u6309\u94ae\u8282\u70b9\u4e0d\u80fd\u914d\u7f6e\u8def\u7531\u6216\u9875\u9762\u8def\u5f84");
            }
            if (hasChild(menu.getId())) {
                throw new ValidationException("\u5b58\u5728\u5b50\u8282\u70b9\u7684\u83dc\u5355\u4e0d\u80fd\u6539\u4e3a\u6309\u94ae");
            }
            return;
        }

        if ("M".equals(menuType)) {
            if (StrUtil.isNotBlank(menu.getPagePath())) {
                throw new ValidationException("\u76ee\u5f55\u8282\u70b9\u4e0d\u80fd\u914d\u7f6e\u9875\u9762\u8def\u5f84");
            }
            return;
        }

        if (StrUtil.isBlank(menu.getPath()) || StrUtil.isBlank(menu.getPagePath())) {
            throw new ValidationException("\u9875\u9762\u83dc\u5355\u5fc5\u987b\u540c\u65f6\u914d\u7f6e\u8def\u7531\u548c\u9875\u9762\u8def\u5f84");
        }
    }

    private void validateParent(Menu menu) {
        Integer parentId = menu.getPid();
        Set<Integer> visitedParentIds = new HashSet<>();
        while (parentId != null && parentId != 0) {
            if (!visitedParentIds.add(parentId)) {
                throw new ValidationException("菜单上级存在循环引用");
            }
            if (parentId.equals(menu.getId())) {
                throw new ValidationException("\u83dc\u5355\u4e0a\u7ea7\u4e0d\u80fd\u662f\u81ea\u8eab\u6216\u81ea\u8eab\u7684\u5b50\u8282\u70b9");
            }
            Menu parent = baseMapper.selectById(parentId);
            if (parent == null || Integer.valueOf(1).equals(parent.getIsDeleted())) {
                throw new ValidationException("\u4e0a\u7ea7\u83dc\u5355\u4e0d\u5b58\u5728");
            }
            if (parentId.equals(menu.getPid())) {
                if ("F".equalsIgnoreCase(parent.getMenuType())) {
                    throw new ValidationException("\u6309\u94ae\u8282\u70b9\u4e0d\u80fd\u4f5c\u4e3a\u4e0a\u7ea7\u83dc\u5355");
                }
            }
            parentId = parent.getPid();
        }
    }

    private boolean hasChild(Integer menuId) {
        if (menuId == null) {
            return false;
        }
        LambdaQueryWrapper<Menu> wrapper = new LambdaQueryWrapper<Menu>()
                .eq(Menu::getPid, menuId)
                .eq(Menu::getIsDeleted, 0);
        return baseMapper.selectCount(wrapper) > 0;
    }

    /** 删除保护：存在子菜单时拒绝删除，避免孤儿菜单与权限黑洞。 */
    private void ensureMenuRemovable(Serializable id) {
        if (id == null) {
            return;
        }
        int menuId;
        try {
            menuId = Integer.parseInt(String.valueOf(id));
        } catch (NumberFormatException e) {
            return;
        }
        if (hasChild(menuId)) {
            throw new ValidationException(Constants.CODE_603, "存在子菜单，不允许删除");
        }
    }

    @Override
    public boolean removeById(Serializable id) {
        ensureMenuRemovable(id);
        boolean result = super.removeById(id);
        if (result) {
            menuCacheInvalidator.invalidateAllAfterCommit();
        }
        return result;
    }

    @Override
    public boolean removeByIds(Collection<?> list) {
        if (list != null) {
            for (Object id : list) {
                ensureMenuRemovable(id instanceof Serializable serializable ? serializable : null);
            }
        }
        boolean result = super.removeByIds(list);
        if (result) {
            menuCacheInvalidator.invalidateAllAfterCommit();
        }
        return result;
    }
}
