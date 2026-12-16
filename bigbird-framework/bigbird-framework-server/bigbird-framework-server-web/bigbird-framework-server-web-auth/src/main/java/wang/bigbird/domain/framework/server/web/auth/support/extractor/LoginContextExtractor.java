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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import wang.bigbird.domain.framework.core.base.constant.CommonConstants;
import wang.bigbird.domain.framework.core.base.enums.AuthPrincipalTypeEnum;
import wang.bigbird.domain.framework.core.base.enums.ChannelEnum;
import wang.bigbird.domain.framework.core.base.enums.DeviceScreenTypeEnum;
import wang.bigbird.domain.framework.core.base.util.JsonUtils;
import wang.bigbird.domain.framework.core.base.util.StringUtils;
import wang.bigbird.domain.framework.server.core.exception.BusinessException;
import wang.bigbird.domain.framework.server.core.support.response.IBaseResponseStatus;
import wang.bigbird.domain.framework.server.web.auth.base.tool.SimpleGrantedAuthorityDeserializer;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.JwtAuthData;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtOrg;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtRole;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtUser;
import wang.bigbird.domain.framework.server.web.auth.support.processor.JwtSecurityProcessor;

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
     * JwtAuthData专用转换器：注册SimpleGrantedAuthority自定义反序列化器，
     * SimpleGrantedAuthority无默认构造器，默认转换器无法反序列化
     */
    private static final ObjectMapper JWT_AUTH_DATA_MAPPER = buildJwtAuthDataMapper();

    private static ObjectMapper buildJwtAuthDataMapper() {
        ObjectMapper mapper = JsonUtils.getRegisterMapper();
        mapper.registerModule(new SimpleModule().addDeserializer(
                SimpleGrantedAuthority.class, new SimpleGrantedAuthorityDeserializer()));
        return mapper;
    }

    /**
     * credentials 结构：tokenId|authId|tenantId
     */
    private static final int IDX_TOKEN_ID = 0;
    private static final int IDX_AUTH_ID = 1;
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
     * 是否用户认证
     *
     * @return 是否用户认证
     */
    public boolean isUserAuthenticated() {
        return isAuthenticated() && AuthPrincipalTypeEnum.USER == (AuthPrincipalTypeEnum.getInstanceByCode(loadJwtAuthData().getType()));
    }

    /**
     * 是否应用认证
     *
     * @return 是否应用认证
     */
    public boolean isClientAuthenticated() {
        return isAuthenticated() && AuthPrincipalTypeEnum.CLIENT == (AuthPrincipalTypeEnum.getInstanceByCode(loadJwtAuthData().getType()));
    }

    /**
     * 是否设备认证
     *
     * @return 是否设备认证
     */
    public boolean isDeviceAuthenticated() {
        return isAuthenticated() && AuthPrincipalTypeEnum.DEVICE == (AuthPrincipalTypeEnum.getInstanceByCode(loadJwtAuthData().getType()));
    }

    /**
     * 获取jwt对应的登录实体权限基础数据
     *
     * @return 登录实体权限基础数据
     */
    public JwtAuthData loadJwtAuthData() {
        return isAuthenticated() ? context().jwtAuthData() : null;
    }

    /**
     * 获取jwt对应的tokenId
     *
     * @return tokenId
     */
    public String loadTokenId() {
        return isAuthenticated() ? context().credentialPart(IDX_TOKEN_ID) : null;
    }

    /**
     * 获取jwt对应的authId
     *
     * @return authId
     */
    public Long loadAuthId() {
        if (isAuthenticated()) {
            String authId = context().credentialPart(IDX_AUTH_ID);
            if (StringUtils.isNumeric(authId)) {
                return Long.valueOf(authId);
            }
        }
        return null;
    }

    /**
     * 获取jwt对应的tenantId
     *
     * @return tenantId
     */
    public Long loadTenantId() {
        return isAuthenticated() ? Long.valueOf(context().credentialPart(IDX_TENANT_ID)) : null;
    }

    /**
     * 获取jwt对应的登录渠道
     *
     * @return 登录渠道
     */
    public ChannelEnum loadLoginChannel() {
        JwtAuthData jwtAuthData = loadJwtAuthData();
        return jwtAuthData != null ? jwtAuthData.getChannel() : null;
    }

    /**
     * 获取jwt对应的登录设备屏幕类型
     *
     * @return 登录设备屏幕类型
     */
    public DeviceScreenTypeEnum loadLoginDeviceScreenType() {
        JwtAuthData jwtAuthData = loadJwtAuthData();
        return jwtAuthData != null ? jwtAuthData.getDeviceScreenType() : null;
    }

    /**
     * 获取jwt对应的登录实体类型
     *
     * @return 登录实体类型
     */
    public String loadJwtAuthType() {
        JwtAuthData jwtAuthData = loadJwtAuthData();
        return jwtAuthData != null ? jwtAuthData.getType() : null;
    }

    /**
     * 获取jwt对应的登录用户
     *
     * @return 登录用户
     */
    public JwtUser loadLoginUser() {
        return isUserAuthenticated() ? context().jwtUser() : null;
    }

    /**
     * 获取jwt对应的登录用户基本信息
     *
     * @return 登录用户基本信息
     */
    public Map<String, Object> loadLoginUserBasicInfo() {
        JwtUser jwtUser = loadLoginUser();
        return jwtUser != null ? jwtUser.getInfos() : null;
    }

    /**
     * 获取jwt对应的登录用户归属的组织
     *
     * @return 登录用户归属的组织
     */
    public List<JwtOrg> loadLoginUserOrg() {
        JwtUser jwtUser = loadLoginUser();
        return jwtUser != null ? jwtUser.getOrgs() : null;
    }

    /**
     * 获取jwt对应的登录用户角色
     *
     * @return 登录用户角色
     */
    public List<JwtRole> loadLoginUserRole() {
        JwtUser jwtUser = loadLoginUser();
        return jwtUser != null ? jwtUser.getRoles() : null;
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
                jwtUser = JsonUtils.json2Object(requirePrincipalJson(), JwtUser.class, JWT_AUTH_DATA_MAPPER);
                jwtUserResolved = true;
            }
            return jwtUser;
        }

        JwtAuthData jwtAuthData() {
            if (!jwtAuthDataResolved) {
                jwtAuthData = JsonUtils.json2Object(requirePrincipalJson(), JwtAuthData.class, JWT_AUTH_DATA_MAPPER);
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
