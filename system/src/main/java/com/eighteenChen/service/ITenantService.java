package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.dto.TenantSaveDTO;
import com.eighteenChen.UserEntity.dto.TenantStatusDTO;
import com.eighteenChen.UserEntity.query.TenantQueryVO;
import com.eighteenChen.framework.common.pojo.PageResult;

public interface ITenantService extends IService<Tenant> {

    PageResult<Tenant> pageTenant(TenantQueryVO query);

    Tenant addTenant(TenantSaveDTO request);

    Tenant addSelfServiceTenant(TenantSaveDTO request, boolean pendingApproval);

    boolean updateTenant(TenantSaveDTO request);

    boolean updateStatus(TenantStatusDTO request);

    Tenant getActiveTenantForLogin(String tenantCode);

    Tenant getActiveTenantForLogin(Long tenantId);
}
