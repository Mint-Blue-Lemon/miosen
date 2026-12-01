package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.ManagementEntity.Api;

import java.util.List;

public interface IApiService extends IService<Api> {

    /**
     * 绑定接口到菜单
     */
    void bindMenu(Long menuId, List<Long> apiIds);

    /**
     * 解绑接口和菜单
     */
    void unbindMenu(Long menuId, List<Long> apiIds);

    /**
     * 查询菜单关联的接口列表
     */
    List<Api> findApisByMenuId(Long menuId);

}
