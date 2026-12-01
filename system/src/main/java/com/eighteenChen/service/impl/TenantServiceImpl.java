package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.dto.TenantSaveDTO;
import com.eighteenChen.UserEntity.dto.TenantStatusDTO;
import com.eighteenChen.UserEntity.query.TenantQueryVO;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.pojo.PageResult;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.mapper.TenantMapper;
import com.eighteenChen.service.ITenantService;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.Locale;

@Service
public class TenantServiceImpl extends ServiceImpl<TenantMapper, Tenant> implements ITenantService {

    private final TenantDefaultRoleService tenantDefaultRoleService;
    private final MenuCacheInvalidator menuCacheInvalidator;

    public TenantServiceImpl(TenantDefaultRoleService tenantDefaultRoleService,
                             MenuCacheInvalidator menuCacheInvalidator) {
        this.tenantDefaultRoleService = tenantDefaultRoleService;
        this.menuCacheInvalidator = menuCacheInvalidator;
    }

    @Override
    public PageResult<Tenant> pageTenant(TenantQueryVO query) {
        return baseMapper.selectPage(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Tenant addTenant(TenantSaveDTO request) {
        return createTenant(request, request.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Tenant addSelfServiceTenant(TenantSaveDTO request, boolean pendingApproval) {
        return createTenant(request, pendingApproval ? 2 : 0);
    }

    private Tenant createTenant(TenantSaveDTO request, Integer requestedStatus) {
        String tenantCode = normalizeTenantCode(request.getTenantCode());
        validateTenantCodeUnique(tenantCode, null);
        Tenant tenant = BeanConvert.to(TenantSaveDTO.class, Tenant.class, request);
        tenant.setId(null);
        tenant.setTenantCode(tenantCode);
        tenant.setName(StrUtil.trim(request.getName()));
        tenant.setStatus(requestedStatus == null ? 0 : requestedStatus);
        save(tenant);
        tenantDefaultRoleService.initializeTenant(tenant);
        return tenant;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTenant(TenantSaveDTO request) {
        if (request.getId() == null) {
            throw new ServiceException(Constants.CODE_400, "租户ID不能为空");
        }
        Tenant existing = getById(request.getId());
        if (existing == null) {
            throw new ServiceException(Constants.CODE_404, "租户不存在");
        }
        String tenantCode = normalizeTenantCode(request.getTenantCode());
        validateTenantCodeUnique(tenantCode, request.getId());
        Tenant tenant = BeanConvert.to(TenantSaveDTO.class, Tenant.class, request);
        tenant.setTenantCode(tenantCode);
        if (tenant.getVersion() == null) {
            tenant.setVersion(existing.getVersion());
        }
        boolean updated = updateById(tenant);
        if (updated) {
            menuCacheInvalidator.invalidateAllAfterCommit();
        }
        return updated;
    }

    private String normalizeTenantCode(String tenantCode) {
        return StrUtil.trim(tenantCode).toUpperCase(Locale.ROOT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(TenantStatusDTO request) {
        if (request.getStatus() != 0 && request.getStatus() != 1) {
            throw new ServiceException(Constants.CODE_400, "租户状态仅支持0正常或1停用");
        }
        Tenant existing = getById(request.getId());
        if (existing == null) {
            throw new ServiceException(Constants.CODE_404, "租户不存在");
        }
        Tenant tenant = new Tenant();
        tenant.setId(request.getId());
        tenant.setStatus(request.getStatus());
        tenant.setVersion(request.getVersion() != null ? request.getVersion() : existing.getVersion());
        boolean updated = updateById(tenant);
        if (updated) {
            menuCacheInvalidator.invalidateAllAfterCommit();
        }
        return updated;
    }

    @Override
    public Tenant getActiveTenantForLogin(String tenantCode) {
        if (StrUtil.isBlank(tenantCode)) {
            throw new com.eighteenChen.framework.common.exception.ValidationException(Constants.CODE_600, "请输入企业编码");
        }
        Tenant tenant = getOne(new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getTenantCode, tenantCode.trim())
                .last("LIMIT 1"));
        return validateLoginTenant(tenant);
    }

    @Override
    public Tenant getActiveTenantForLogin(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            throw new com.eighteenChen.framework.common.exception.ValidationException(Constants.CODE_600, "请选择有效租户");
        }
        return validateLoginTenant(getById(tenantId));
    }

    private Tenant validateLoginTenant(Tenant tenant) {
        if (tenant == null || tenant.getStatus() == null || tenant.getStatus() != 0) {
            throw new com.eighteenChen.framework.common.exception.ValidationException(Constants.CODE_600, "企业不存在或已停用");
        }
        if (tenant.getExpireTime() != null && tenant.getExpireTime().before(new Date())) {
            throw new com.eighteenChen.framework.common.exception.ValidationException(Constants.CODE_600, "企业服务已到期，请联系平台管理员");
        }
        return tenant;
    }

    private void validateTenantCodeUnique(String tenantCode, Long excludeId) {
        LambdaQueryWrapper<Tenant> wrapper = new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getTenantCode, tenantCode);
        if (excludeId != null) {
            wrapper.ne(Tenant::getId, excludeId);
        }
        if (count(wrapper) > 0) {
            throw new ServiceException(Constants.CODE_400, "租户编码已存在");
        }
    }

}
