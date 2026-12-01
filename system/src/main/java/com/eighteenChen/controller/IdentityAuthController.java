package com.eighteenChen.controller;

import com.eighteenChen.AuthEntity.dto.LdapLoginDTO;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.web.aspect.DeviceAspect;
import com.eighteenChen.framework.web.aspect.IpAspect;
import com.eighteenChen.service.IIdentityAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "统一身份源登录")
@RestController
@RequestMapping("/identity")
public class IdentityAuthController {

    @Resource
    private IIdentityAuthService identityAuthService;

    @Operation(summary = "LDAP 登录")
    @PostMapping("/ldap/login")
    public Result ldapLogin(@RequestBody @Valid LdapLoginDTO request) {
        return Result.success(identityAuthService.loginByLdap(request, DeviceAspect.getDevice(), IpAspect.getIp()));
    }

    @Operation(summary = "SAML ACS 回调")
    @PostMapping("/saml/acs/{providerType}")
    public Result samlAcs(@PathVariable String providerType,
                          @RequestParam("SAMLResponse") String samlResponse,
                          @RequestParam(value = "RelayState", required = false) String relayState) {
        return Result.success(identityAuthService.handleSamlAcs(providerType, samlResponse, relayState,
                DeviceAspect.getDevice(), IpAspect.getIp()));
    }
}
