package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelAccountSaveDTO;
import com.eighteenChen.mapper.NotifyChannelAccountMapper;
import com.eighteenChen.mapper.NotifyChannelTemplateMapper;
import com.eighteenChen.security.NotifyCredentialCryptoService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotifyChannelAccountServiceImplTest {

    @Test
    void updateKeepsExistingMaskedCredentials() {
        NotifyCredentialCryptoService cryptoService = mock(NotifyCredentialCryptoService.class);
        NotifyChannelTemplateMapper templateMapper = mock(NotifyChannelTemplateMapper.class);
        NotifyChannelAccountMapper accountMapper = mock(NotifyChannelAccountMapper.class);
        NotifyChannelAccountServiceImpl service = new NotifyChannelAccountServiceImpl(cryptoService, templateMapper);
        ReflectionTestUtils.setField(service, "baseMapper", accountMapper);

        NotifyChannelAccount existing = emailAccount();
        when(accountMapper.selectById(7L)).thenReturn(existing);
        when(accountMapper.updateById(any(NotifyChannelAccount.class))).thenReturn(1);

        NotifyChannelAccountSaveDTO request = emailRequest();
        request.setId(7L);
        request.setUsername("sm****er");
        request.setSecret(null);

        NotifyChannelAccount saved = service.saveAccount(request);

        assertEquals("smtp-user", saved.getUsername());
        assertEquals("encrypted-secret", saved.getSecretCiphertext());
        verify(cryptoService, never()).encrypt(any());
    }

    @Test
    void deleteRejectsAccountReferencedByTemplate() {
        NotifyCredentialCryptoService cryptoService = mock(NotifyCredentialCryptoService.class);
        NotifyChannelTemplateMapper templateMapper = mock(NotifyChannelTemplateMapper.class);
        NotifyChannelAccountMapper accountMapper = mock(NotifyChannelAccountMapper.class);
        NotifyChannelAccountServiceImpl service = new NotifyChannelAccountServiceImpl(cryptoService, templateMapper);
        ReflectionTestUtils.setField(service, "baseMapper", accountMapper);

        when(accountMapper.selectById(7L)).thenReturn(emailAccount());
        when(templateMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service.deleteAccount(7L));

        assertEquals("渠道账户正在被通知模板使用，请先解除模板绑定", error.getMessage());
        verify(accountMapper, never()).deleteById(7L);
    }

    private NotifyChannelAccount emailAccount() {
        NotifyChannelAccount account = new NotifyChannelAccount();
        account.setId(7L);
        account.setName("SMTP primary");
        account.setChannel("email");
        account.setProvider("smtp");
        account.setStatus(0);
        account.setIsDefault(0);
        account.setHost("smtp.example.com");
        account.setPort(465);
        account.setUsername("smtp-user");
        account.setSecretCiphertext("encrypted-secret");
        account.setSenderAddress("notify@example.com");
        account.setSslEnabled(1);
        account.setStarttlsEnabled(0);
        account.setIsDeleted(0);
        return account;
    }

    private NotifyChannelAccountSaveDTO emailRequest() {
        NotifyChannelAccountSaveDTO request = new NotifyChannelAccountSaveDTO();
        request.setName("SMTP primary");
        request.setChannel("email");
        request.setProvider("smtp");
        request.setStatus(0);
        request.setIsDefault(0);
        request.setHost("smtp.example.com");
        request.setPort(465);
        request.setSenderAddress("notify@example.com");
        request.setSslEnabled(1);
        request.setStarttlsEnabled(0);
        return request;
    }
}
