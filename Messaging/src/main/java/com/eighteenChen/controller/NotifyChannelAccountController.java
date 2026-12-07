package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelAccountSaveDTO;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelAccountTestDTO;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.INotifyChannelAccountService;
import com.eighteenChen.service.channel.ChannelDispatcher;
import com.eighteenChen.service.channel.ChannelMessage;
import com.eighteenChen.service.channel.ChannelSendResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台级邮件与短信渠道账户维护。
 */
@PlatformAdminOnly
@RestController
@RequestMapping("notify/channel-account")
@Tag(name = "通知渠道账户")
public class NotifyChannelAccountController {

    private final INotifyChannelAccountService accountService;
    private final ChannelDispatcher channelDispatcher;

    public NotifyChannelAccountController(INotifyChannelAccountService accountService,
                                          ChannelDispatcher channelDispatcher) {
        this.accountService = accountService;
        this.channelDispatcher = channelDispatcher;
    }

    @Operation(summary = "查询通知渠道账户")
    @GetMapping
    public Result<?> list(@RequestParam(required = false) String channel) {
        List<Map<String, Object>> accounts = accountService.listAccounts(channel).stream()
                .map(this::toView)
                .toList();
        return Result.success(accounts);
    }

    @Operation(summary = "查询通知渠道账户详情")
    @GetMapping("/{id}")
    public Result<?> get(@PathVariable Long id) {
        NotifyChannelAccount account = accountService.getById(id);
        return account == null ? Result.error(Constants.CODE_602, "通知渠道账户不存在") : Result.success(toView(account));
    }

    @OperationLog(title = "通知渠道账户", businessType = "UPDATE", saveParam = false)
    @Operation(summary = "新增或修改通知渠道账户")
    @PostMapping
    public Result<?> save(@RequestBody @Valid NotifyChannelAccountSaveDTO request) {
        return Result.success(toView(accountService.saveAccount(request)));
    }

    @OperationLog(title = "通知渠道账户", businessType = "DELETE")
    @Operation(summary = "删除通知渠道账户")
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        return accountService.deleteAccount(id) ? Result.success() : Result.error(Constants.CODE_602, "通知渠道账户不存在");
    }

    @OperationLog(title = "通知渠道账户测试", businessType = "OTHER")
    @Operation(summary = "测试通知渠道账户")
    @PostMapping("/{id}/test")
    public Result<?> test(@PathVariable Long id, @RequestBody @Valid NotifyChannelAccountTestDTO request) {
        NotifyChannelAccount account = accountService.getById(id);
        if (account == null) {
            return Result.error(Constants.CODE_602, "通知渠道账户不存在");
        }
        if (!Integer.valueOf(0).equals(account.getStatus())) {
            return Result.error(Constants.CODE_603, "通知渠道账户已停用");
        }
        String title = StrUtil.blankToDefault(request.getTitle(), "Miosen 通知渠道测试");
        String content = StrUtil.blankToDefault(request.getContent(), "这是一条通知渠道连通性测试消息。");
        ChannelSendResult result = channelDispatcher.dispatch(new ChannelMessage(
                null, account.getId(), "CHANNEL_ACCOUNT_TEST", account.getChannel(),
                request.getRecipient().trim(), title, content, request.getProviderTemplateCode(),
                request.getProviderSignName(), request.getProviderParams()));
        return Result.success(result);
    }

    private Map<String, Object> toView(NotifyChannelAccount account) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", account.getId());
        view.put("name", account.getName());
        view.put("channel", account.getChannel());
        view.put("provider", account.getProvider());
        view.put("status", account.getStatus());
        view.put("isDefault", account.getIsDefault());
        view.put("host", account.getHost());
        view.put("port", account.getPort());
        view.put("username", mask(account.getUsername()));
        view.put("usernameConfigured", StrUtil.isNotBlank(account.getUsername()));
        view.put("secretConfigured", account.getSecretCiphertext() != null && !account.getSecretCiphertext().isBlank());
        view.put("senderAddress", account.getSenderAddress());
        view.put("regionId", account.getRegionId());
        view.put("accessKeyId", mask(account.getAccessKeyId()));
        view.put("accessKeyIdConfigured", StrUtil.isNotBlank(account.getAccessKeyId()));
        view.put("signName", account.getSignName());
        view.put("sslEnabled", account.getSslEnabled());
        view.put("starttlsEnabled", account.getStarttlsEnabled());
        view.put("description", account.getDescription());
        view.put("version", account.getVersion());
        view.put("updateTime", account.getUpdateTime());
        return view;
    }

    private String mask(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        if (value.length() <= 4) {
            return "****";
        }
        return value.substring(0, 2) + "****" + value.substring(value.length() - 2);
    }
}
