package com.eighteenChen.service.impl.social;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.AuthEntity.dto.SocialProviderSaveDTO;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialProviderConfigVO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.mapper.SocialProviderMapper;
import com.eighteenChen.service.ISocialProviderService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SocialProviderServiceImpl extends ServiceImpl<SocialProviderMapper, SocialProvider>
        implements ISocialProviderService {

    @Override
    public List<SocialProviderConfigVO> listAll() {
        return list().stream().map(this::toConfigVO).toList();
    }

    @Override
    public boolean saveOrUpdateProvider(SocialProviderSaveDTO request) {
        SocialProvider provider = BeanConvert.to(SocialProviderSaveDTO.class, SocialProvider.class, request);
        if (request.getId() != null) {
            SocialProvider existing = getById(request.getId());
            if (existing == null) {
                throw new ValidationException("Provider不存在");
            }
            if (StrUtil.isBlank(request.getClientSecret())) {
                provider.setClientSecret(existing.getClientSecret());
            }
        } else if (StrUtil.isBlank(request.getClientSecret())) {
            throw new ValidationException("新增Provider时必须填写Client Secret");
        }
        fillVersion(provider);
        return saveOrUpdate(provider);
    }

    @Override
    public void toggleStatus(Long id, Integer status) {
        SocialProvider provider = getById(id);
        if (provider != null) {
            provider.setStatus(status);
            updateById(provider);
        }
    }

    private void fillVersion(SocialProvider provider) {
        if (provider.getVersion() == null && provider.getId() != null) {
            SocialProvider db = getById(provider.getId());
            if (db != null) {
                provider.setVersion(db.getVersion());
            }
        }
    }

    private SocialProviderConfigVO toConfigVO(SocialProvider provider) {
        SocialProviderConfigVO vo = new SocialProviderConfigVO();
        vo.setId(provider.getId());
        vo.setProviderType(provider.getProviderType());
        vo.setProviderName(provider.getProviderName());
        vo.setProtocolType(provider.getProtocolType());
        vo.setClientId(provider.getClientId());
        vo.setAuthorizeUrl(provider.getAuthorizeUrl());
        vo.setTokenUrl(provider.getTokenUrl());
        vo.setUserinfoUrl(provider.getUserinfoUrl());
        vo.setScope(provider.getScope());
        vo.setRedirectUri(provider.getRedirectUri());
        vo.setExtraConfig(provider.getExtraConfig());
        vo.setStatus(provider.getStatus());
        vo.setSortNum(provider.getSortNum());
        vo.setVersion(provider.getVersion());
        vo.setClientSecretConfigured(StrUtil.isNotBlank(provider.getClientSecret()));
        return vo;
    }
}
