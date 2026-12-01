package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.AuthEntity.dto.SocialProviderSaveDTO;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialProviderConfigVO;

import java.util.List;

public interface ISocialProviderService extends IService<SocialProvider> {

    List<SocialProviderConfigVO> listAll();

    boolean saveOrUpdateProvider(SocialProviderSaveDTO request);

    void toggleStatus(Long id, Integer status);
}
