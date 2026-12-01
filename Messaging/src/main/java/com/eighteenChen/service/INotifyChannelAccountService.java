package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelAccountSaveDTO;

import java.util.List;

public interface INotifyChannelAccountService extends IService<NotifyChannelAccount> {

    NotifyChannelAccount saveAccount(NotifyChannelAccountSaveDTO request);

    boolean deleteAccount(Long id);

    List<NotifyChannelAccount> listAccounts(String channel);

    NotifyChannelAccount findAvailable(Long accountId, String channel);

    String decryptSecret(NotifyChannelAccount account);
}
