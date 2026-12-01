package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.UserEntity.Menu;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author
 * @since
 */
public interface IMenuService extends IService<Menu> {

    List<Menu> findMenus(String name);
}
