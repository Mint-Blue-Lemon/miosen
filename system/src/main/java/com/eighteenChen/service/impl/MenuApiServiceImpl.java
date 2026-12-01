package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.ManagementEntity.MenuApi;
import com.eighteenChen.mapper.MenuApiMapper;
import com.eighteenChen.service.IMenuApiService;
import org.springframework.stereotype.Service;

@Service
public class MenuApiServiceImpl extends ServiceImpl<MenuApiMapper, MenuApi> implements IMenuApiService {
}
