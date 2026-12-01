package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.ManagementEntity.MenuApi;
import com.eighteenChen.mapper.ApiMapper;
import com.eighteenChen.mapper.MenuApiMapper;
import com.eighteenChen.service.IApiService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * system 模块只保留 sys_api 管理端职责：菜单绑定、单条更新、列表查询。
 * 接口扫描/同步/缓存预热已迁移到 framework.ApiSyncService。
 */
@Service
public class ApiServiceImpl extends ServiceImpl<ApiMapper, Api> implements IApiService {

    @Resource
    private MenuApiMapper menuApiMapper;

    @Override
    @Transactional
    public void bindMenu(Long menuId, List<Long> apiIds) {
        if (menuId == null || apiIds == null || apiIds.isEmpty()) {
            return;
        }
        for (Long apiId : apiIds) {
            if (apiId != null) {
                Api api = getById(apiId);
                if (api == null) {
                    throw new IllegalArgumentException("接口不存在: " + apiId);
                }
                menuApiMapper.activateMenuApi(menuId, apiId);
                // 菜单关联就是接口需要细粒度授权的显式声明。不能要求管理员再
                // 额外修改一次 perm_type，否则新建关联会被登录后开放策略绕过。
                if (!Integer.valueOf(0).equals(api.getPermType())) {
                    Api update = new Api();
                    update.setId(apiId);
                    update.setPermType(0);
                    updateById(update);
                }
            }
        }
    }

    @Override
    @Transactional
    public void unbindMenu(Long menuId, List<Long> apiIds) {
        menuApiMapper.deleteByMenuIdAndApiIds(menuId, apiIds);
    }

    @Override
    public List<Api> findApisByMenuId(Long menuId) {
        List<MenuApi> menuApis = menuApiMapper.selectByMenuId(menuId);
        if (menuApis.isEmpty()) return Collections.emptyList();

        List<Long> apiIds = menuApis.stream().map(MenuApi::getApiId).collect(Collectors.toList());
        return listByIds(apiIds);
    }

}
