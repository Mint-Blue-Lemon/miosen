package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelAccountSaveDTO;
import com.eighteenChen.mapper.NotifyChannelAccountMapper;
import com.eighteenChen.mapper.NotifyChannelTemplateMapper;
import com.eighteenChen.security.NotifyCredentialCryptoService;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.service.INotifyChannelAccountService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class NotifyChannelAccountServiceImpl
        extends ServiceImpl<NotifyChannelAccountMapper, NotifyChannelAccount>
        implements INotifyChannelAccountService {

    private static final Set<String> CHANNELS = Set.of("email", "sms");

    private final NotifyCredentialCryptoService cryptoService;
    private final NotifyChannelTemplateMapper channelTemplateMapper;

    public NotifyChannelAccountServiceImpl(NotifyCredentialCryptoService cryptoService,
                                           NotifyChannelTemplateMapper channelTemplateMapper) {
        this.cryptoService = cryptoService;
        this.channelTemplateMapper = channelTemplateMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NotifyChannelAccount saveAccount(NotifyChannelAccountSaveDTO request) {
        String channel = normalize(request.getChannel());
        String provider = normalize(request.getProvider());
        validateProvider(channel, provider);

        NotifyChannelAccount account = request.getId() == null ? new NotifyChannelAccount() : getById(request.getId());
        if (account == null) {
            throw new IllegalArgumentException("通知渠道账户不存在");
        }
        if (request.getId() != null && (!channel.equals(account.getChannel()) || !provider.equals(account.getProvider()))) {
            throw new IllegalArgumentException("已创建的渠道账户不允许变更渠道或供应商");
        }
        account.setId(request.getId());
        account.setName(request.getName().trim());
        account.setChannel(channel);
        account.setProvider(provider);
        account.setStatus(request.getStatus() == null ? 0 : request.getStatus());
        account.setIsDefault(request.getIsDefault() == null ? 0 : request.getIsDefault());
        account.setHost(StrUtil.trim(request.getHost()));
        account.setPort(request.getPort());
        if (request.getId() == null || shouldReplaceMaskedValue(request.getUsername())) {
            account.setUsername(StrUtil.trim(request.getUsername()));
        }
        account.setSenderAddress(StrUtil.trim(request.getSenderAddress()));
        account.setRegionId(StrUtil.blankToDefault(StrUtil.trim(request.getRegionId()), "cn-hangzhou"));
        if (request.getId() == null || shouldReplaceMaskedValue(request.getAccessKeyId())) {
            account.setAccessKeyId(StrUtil.trim(request.getAccessKeyId()));
        }
        account.setSignName(StrUtil.trim(request.getSignName()));
        account.setSslEnabled(request.getSslEnabled() == null ? 0 : request.getSslEnabled());
        account.setStarttlsEnabled(request.getStarttlsEnabled() == null ? 0 : request.getStarttlsEnabled());
        account.setDescription(StrUtil.trim(request.getDescription()));
        account.setVersion(request.getVersion() == null ? account.getVersion() : request.getVersion());
        account.setIsDeleted(0);

        if (StrUtil.isNotBlank(request.getSecret())) {
            account.setSecretCiphertext(cryptoService.encrypt(request.getSecret()));
        } else if (request.getId() == null) {
            throw new IllegalArgumentException("新增通知渠道账户必须填写密钥或密码");
        }
        validateRequiredFields(account);

        if (Integer.valueOf(1).equals(account.getIsDefault())) {
            baseMapper.update(null, new LambdaUpdateWrapper<NotifyChannelAccount>()
                    .eq(NotifyChannelAccount::getChannel, channel)
                    .eq(NotifyChannelAccount::getIsDeleted, 0)
                    .set(NotifyChannelAccount::getIsDefault, 0));
        }
        if (!saveOrUpdate(account)) {
            throw new ValidationException("通知渠道账户已变更，请刷新后重试");
        }
        return getById(account.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAccount(Long id) {
        if (id == null || getById(id) == null) {
            return false;
        }
        Long referenceCount = channelTemplateMapper.selectCount(
                new LambdaQueryWrapper<NotifyChannelTemplate>()
                        .eq(NotifyChannelTemplate::getChannelAccountId, id)
                        .eq(NotifyChannelTemplate::getIsDeleted, 0));
        if (referenceCount != null && referenceCount > 0) {
            throw new IllegalArgumentException("渠道账户正在被通知模板使用，请先解除模板绑定");
        }
        return removeById(id);
    }

    @Override
    public List<NotifyChannelAccount> listAccounts(String channel) {
        return baseMapper.selectByChannel(StrUtil.isBlank(channel) ? null : normalize(channel));
    }

    @Override
    public NotifyChannelAccount findAvailable(Long accountId, String channel) {
        NotifyChannelAccount account = accountId == null ? baseMapper.selectDefault(channel) : getById(accountId);
        if (account == null || !normalize(channel).equals(account.getChannel())
                || !Integer.valueOf(0).equals(account.getStatus())) {
            return null;
        }
        return account;
    }

    @Override
    public String decryptSecret(NotifyChannelAccount account) {
        return account == null ? null : cryptoService.decrypt(account.getSecretCiphertext());
    }

    private void validateProvider(String channel, String provider) {
        if (!CHANNELS.contains(channel)) {
            throw new IllegalArgumentException("通知渠道仅支持 email 或 sms");
        }
        if ("email".equals(channel) && !"smtp".equals(provider)) {
            throw new IllegalArgumentException("邮件渠道当前仅支持 smtp");
        }
        if ("sms".equals(channel) && !"aliyun".equals(provider)) {
            throw new IllegalArgumentException("短信渠道当前仅支持 aliyun");
        }
    }

    private void validateRequiredFields(NotifyChannelAccount account) {
        if ("email".equals(account.getChannel())) {
            if (StrUtil.hasBlank(account.getHost(), account.getUsername(), account.getSenderAddress())
                    || account.getPort() == null) {
                throw new IllegalArgumentException("SMTP 账户必须填写服务器、端口、用户名和发件地址");
            }
        } else if (StrUtil.isBlank(account.getAccessKeyId())) {
            throw new IllegalArgumentException("阿里云短信账户必须填写 AccessKey ID");
        }
    }

    private boolean shouldReplaceMaskedValue(String value) {
        return StrUtil.isNotBlank(value) && !value.contains("****");
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
