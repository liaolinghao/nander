/*
 * Copyright (c) 2026 廖凌浩 / 鸟域
 *
 * Licensed under the Mulan PSL v2.
 * You can use this software according to the terms and conditions of the Mulan PSL v2.
 * You may obtain a copy of Mulan PSL v2 at:
 *          http://license.coscl.org.cn/MulanPSL2
 * THIS SOFTWARE IS PROVIDED ON AN "AS IS" BASIS, WITHOUT WARRANTIES OF ANY KIND,
 * EITHER EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO NON-INFRINGEMENT,
 * MERCHANTABILITY OR FIT FOR A PARTICULAR PURPOSE.
 * See the Mulan PSL v2 for more details.
 */
package wang.bigbird.domain.framework.server.web.auth.support.extractor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import wang.bigbird.domain.framework.core.base.constant.CommonConstants;
import wang.bigbird.domain.framework.core.base.util.CollectionUtils;
import wang.bigbird.domain.framework.core.base.util.JsonUtils;
import wang.bigbird.domain.framework.server.core.exception.BusinessException;
import wang.bigbird.domain.framework.server.core.support.response.IBaseResponseStatus;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.JwtAuthData;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtOrg;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtRole;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtUser;
import wang.bigbird.domain.framework.server.web.auth.support.processor.JwtSecurityProcessor;
import wang.bigbird.domain.framework.server.web.core.base.enums.ChannelEnum;
import wang.bigbird.domain.framework.server.web.core.base.enums.DeviceScreenTypeEnum;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 登录身份解析组件
 *
 * @author Bigbird
 */
@Component
public class LoginContextExtractor {

    /**
     * 请求级缓存键
     */
    private static final String CTX_ATTR = LoginContextExtractor.class.getName() + ".LOGIN_CONTEXT";

    /**
     * credentials 结构：tokenId|userId|tenantId
     */
    private static final int IDX_TOKEN_ID = 0;
    private static final int IDX_USER_ID = 1;
    private static final int IDX_TENANT_ID = 2;
    private static final int MIN_PARTS = 3;

    @Autowired
    private JwtSecurityProcessor jwtSecurityProcessor;

    /**
     * 是否开启JWT校验
     *
     * @return 是否开启JWT校验
     */
    public boolean isJwtEnabled() {
        return jwtSecurityProcessor.isEnableJwtSecurity();
    }

    /**
     * 是否完成认证
     *
     * @return 是否完成认证
     */
    public boolean isAuthenticated() {
        return isJwtEnabled() && !(currentAuthentication() instanceof AnonymousAuthenticationToken);
    }

    /**
     * 获取jwt对应的tokenId
     *
     * @return tokenId
     */
    public String loadTokenId() {
        return isJwtEnabled() ? context().credentialPart(IDX_TOKEN_ID) : null;
    }

    /**
     * 获取jwt对应的userId
     *
     * @return userId
     */
    public Long loadUserId() {
        return isJwtEnabled() ? Long.valueOf(context().credentialPart(IDX_USER_ID)) : null;
    }

    /**
     * 获取jwt对应的tenantId
     *
     * @return tenantId
     */
    public Long loadTenantId() {
        return isJwtEnabled() ? Long.valueOf(context().credentialPart(IDX_TENANT_ID)) : null;
    }

    /**
     * 获取jwt对应的登录用户
     *
     * @return 登录用户
     */
    public JwtUser loadLoginUser() {
        return isJwtEnabled() ? context().jwtUser() : null;
    }

    /**
     * 获取jwt对应的登录用户归属的组织
     *
     * @return 登录用户归属的组织
     */
    public List<JwtOrg> loadLoginUserOrg() {
        return isJwtEnabled() ? context().jwtUser().getOrgs() : null;
    }

    /**
     * 获取jwt对应的登录用户基本信息
     *
     * @return 登录用户基本信息
     */
    public Map<String, Object> loadLoginUserBasicInfo() {
        return isJwtEnabled() ? context().jwtUser().getInfos() : null;
    }

    /**
     * 获取jwt对应的登录渠道
     *
     * @return 登录渠道
     */
    public ChannelEnum loadLoginUserChannel() {
        return isJwtEnabled() ? context().jwtUser().getChannel() : null;
    }

    /**
     * 获取jwt对应的登录设备屏幕类型
     *
     * @return 登录设备屏幕类型
     */
    public DeviceScreenTypeEnum loadLoginUserDeviceScreenType() {
        return isJwtEnabled() ? context().jwtUser().getDeviceScreenType() : null;
    }

    /**
     * 获取jwt对应的登录用户权限基础数据
     *
     * @return 登录用户权限基础数据
     */
    public JwtAuthData loadLoginUserJwtAuthData() {
        return isJwtEnabled() ? context().jwtAuthData() : null;
    }

    /**
     * 获取jwt对应的登录用户角色
     *
     * @return 登录用户角色
     */
    public List<JwtRole> loadLoginUserRole() {
        if (!isJwtEnabled()) {
            return null;
        }
        Collection<? extends GrantedAuthority> authorities = requireAuthentication().getAuthorities();
        return CollectionUtils.convertToList(authorities, authority -> {
            if (authority instanceof JwtRole) {
                return (JwtRole) authority;
            }
            return null;
        });
    }

    private Authentication currentAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /**
     * 已登录校验：未开启 JWT 由调用方提前返回，走到这里说明必须已认证
     */
    private Authentication requireAuthentication() {
        Authentication authentication = currentAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            throw BusinessException.of(IBaseResponseStatus.USER_NOT_LOGIN);
        }
        return authentication;
    }

    /**
     * 取当前请求的上下文持有者；同一请求内只创建一次，JwtUser / JwtAuthData 惰性解析且只解析一次。
     * 拿不到 RequestAttributes（定时任务、MQ 消费者、异步线程）时退化为每次新建，不抛异常。
     */
    private LoginContext context() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return LoginContext.of(requireAuthentication());
        }
        Object cached = attributes.getAttribute(CTX_ATTR, RequestAttributes.SCOPE_REQUEST);
        if (cached instanceof LoginContext) {
            return (LoginContext) cached;
        }
        LoginContext created = LoginContext.of(requireAuthentication());
        attributes.setAttribute(CTX_ATTR, created, RequestAttributes.SCOPE_REQUEST);
        return created;
    }


    static final class LoginContext {

        private final Authentication authentication;

        /**
         * 惰性解析的 credentials 分段
         */
        private String[] credentialParts;
        /**
         * 惰性解析的 JwtUser
         */
        private JwtUser jwtUser;
        private boolean jwtUserResolved;
        /**
         * 惰性解析的 JwtAuthData
         */
        private JwtAuthData jwtAuthData;
        private boolean jwtAuthDataResolved;

        private LoginContext(Authentication authentication) {
            this.authentication = authentication;
        }

        static LoginContext of(Authentication authentication) {
            return new LoginContext(authentication);
        }

        String credentialPart(int index) {
            if (credentialParts == null) {
                Object credentials = authentication.getCredentials();
                if (!(credentials instanceof String)) {
                    throw BusinessException.of(IBaseResponseStatus.FORBIDDEN_TO_OPERATION);
                }
                String[] parts = ((String) credentials).split(CommonConstants.SEPARATOR);
                if (parts.length < MIN_PARTS) {
                    throw BusinessException.of(IBaseResponseStatus.USER_NOT_LOGIN);
                }
                credentialParts = parts;
            }
            return credentialParts[index].trim();
        }

        JwtUser jwtUser() {
            if (!jwtUserResolved) {
                jwtUser = JsonUtils.json2Object(requirePrincipalJson(), JwtUser.class);
                jwtUserResolved = true;
            }
            return jwtUser;
        }

        JwtAuthData jwtAuthData() {
            if (!jwtAuthDataResolved) {
                jwtAuthData = JsonUtils.json2Object(requirePrincipalJson(), JwtAuthData.class);
                jwtAuthDataResolved = true;
            }
            return jwtAuthData;
        }

        private String requirePrincipalJson() {
            if (!(authentication instanceof UsernamePasswordAuthenticationToken)) {
                throw BusinessException.of(IBaseResponseStatus.FORBIDDEN_TO_OPERATION);
            }
            return (String) authentication.getPrincipal();
        }
    }

}
