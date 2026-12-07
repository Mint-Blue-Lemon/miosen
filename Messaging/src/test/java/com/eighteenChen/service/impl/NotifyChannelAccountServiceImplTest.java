package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelAccountSaveDTO;
import com.eighteenChen.mapper.NotifyChannelAccountMapper;
import com.eighteenChen.mapper.NotifyChannelTemplateMapper;
import com.eighteenChen.security.NotifyCredentialCryptoService;
import com.eighteenChen.framework.common.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doAnswer;

class NotifyChannelAccountServiceImplTest {

    @Test
    void updateKeepsExistingMaskedCredentials() {
        NotifyCredentialCryptoService cryptoService = mock(NotifyCredentialCryptoService.class);
        NotifyChannelTemplateMapper templateMapper = mock(NotifyChannelTemplateMapper.class);
        NotifyChannelAccountMapper accountMapper = mock(NotifyChannelAccountMapper.class);
        NotifyChannelAccountServiceImpl service = spy(new NotifyChannelAccountServiceImpl(cryptoService, templateMapper));
        ReflectionTestUtils.setField(service, "baseMapper", accountMapper);

        NotifyChannelAccount existing = emailAccount();
        when(accountMapper.selectById(7L)).thenReturn(existing);
        doReturn(true).when(service).saveOrUpdate(any(NotifyChannelAccount.class));

        NotifyChannelAccountSaveDTO request = emailRequest();
        request.setId(7L);
        request.setUsername("sm****er");
        request.setSecret(null);

        NotifyChannelAccount saved = service.saveAccount(request);

        assertEquals("smtp-user", saved.getUsername());
        assertEquals("encrypted-secret", saved.getSecretCiphertext());
        assertEquals(2L, saved.getVersion());
        verify(cryptoService, never()).encrypt(any());
    }

    @Test
    void staleUpdateDoesNotPretendCredentialsWereSaved() {
        NotifyChannelAccountMapper accountMapper = mock(NotifyChannelAccountMapper.class);
        NotifyChannelAccountServiceImpl service = spy(new NotifyChannelAccountServiceImpl(
                mock(NotifyCredentialCryptoService.class), mock(NotifyChannelTemplateMapper.class)));
        ReflectionTestUtils.setField(service, "baseMapper", accountMapper);
        when(accountMapper.selectById(7L)).thenReturn(emailAccount());
        doReturn(false).when(service).saveOrUpdate(any(NotifyChannelAccount.class));
        NotifyChannelAccountSaveDTO request = emailRequest();
        request.setId(7L);
        request.setVersion(1L);

        assertThrows(ValidationException.class, () -> service.saveAccount(request));
    }

    @Test
    void creationReturnsTheDatabaseGeneratedVersion() {
        NotifyChannelAccountMapper accountMapper = mock(NotifyChannelAccountMapper.class);
        NotifyCredentialCryptoService cryptoService = mock(NotifyCredentialCryptoService.class);
        NotifyChannelAccountServiceImpl service = spy(new NotifyChannelAccountServiceImpl(
                cryptoService, mock(NotifyChannelTemplateMapper.class)));
        ReflectionTestUtils.setField(service, "baseMapper", accountMapper);
        NotifyChannelAccount persisted = emailAccount();
        when(accountMapper.selectById(7L)).thenReturn(persisted);
        when(cryptoService.encrypt("test-password")).thenReturn("encrypted-secret");
        doAnswer(invocation -> {
            invocation.getArgument(0, NotifyChannelAccount.class).setId(7L);
            return true;
        }).when(service).saveOrUpdate(any(NotifyChannelAccount.class));
        NotifyChannelAccountSaveDTO request = emailRequest();
        request.setUsername("smtp-user");
        request.setSecret("test-password");

        assertEquals(2L, service.saveAccount(request).getVersion());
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
        account.setVersion(2L);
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
