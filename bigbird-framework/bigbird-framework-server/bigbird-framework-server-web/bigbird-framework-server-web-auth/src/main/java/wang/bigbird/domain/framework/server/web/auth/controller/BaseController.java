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
package wang.bigbird.domain.framework.server.web.auth.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import wang.bigbird.domain.framework.server.web.auth.base.enums.MutexTypeEnum;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.JwtAuthData;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtOrg;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtRole;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtUser;
import wang.bigbird.domain.framework.server.web.auth.support.extractor.LoginContextExtractor;
import wang.bigbird.domain.framework.server.web.auth.support.processor.JwtSecurityProcessor;
import wang.bigbird.domain.framework.server.web.core.base.enums.ChannelEnum;
import wang.bigbird.domain.framework.server.web.core.base.enums.DeviceScreenTypeEnum;

import java.util.List;
import java.util.Map;

/**
 * 存放控制器的公共逻辑
 *
 * @author Bigbird
 */
public class BaseController {

    @Autowired
    protected JwtSecurityProcessor jwtSecurityProcessor;

    @Autowired
    protected LoginContextExtractor loginContextExtractor;

    /**
     * 获取当前登录Access Token ID
     *
     * @return 当前登录Access Token ID
     */
    protected String loadTokenId() {
        return loginContextExtractor.loadTokenId();
    }

    /**
     * 获取当前登录用户ID
     *
     * @return 登录用户ID
     */
    protected Long loadLoginUserId() {
        return loginContextExtractor.loadUserId();
    }

    /**
     * 获取当前登录用户所属租户ID
     *
     * @return 登录用户所属租户ID
     */
    protected Long loadTenantId() {
        return loginContextExtractor.loadTenantId();
    }

    /**
     * 获取当前登录用户角色
     *
     * @return
     */
    protected List<JwtRole> loadLoginUserRole() {
        return loginContextExtractor.loadLoginUserRole();
    }

    /**
     * 获取当前登录用户组织
     *
     * @return
     */
    protected List<JwtOrg> loadLoginUserOrg() {
        return loginContextExtractor.loadLoginUserOrg();
    }

    /**
     * 获取登录用户基本信息
     *
     * @return
     */
    protected Map<String, Object> loadLoginUserBasicInfo() {
        return loginContextExtractor.loadLoginUserBasicInfo();
    }

    /**
     * 获取登录用户渠道
     *
     * @return
     */
    protected ChannelEnum loadLoginUserChannel() {
        return loginContextExtractor.loadLoginUserChannel();
    }

    /**
     * 获取登录用户设备屏幕类型
     *
     * @return
     */
    protected DeviceScreenTypeEnum loadLoginUserDeviceScreenType() {
        return loginContextExtractor.loadLoginUserDeviceScreenType();
    }

    /**
     * 获取登录用户信息实体
     *
     * @return
     */
    protected JwtAuthData loadLoginUserJwtAuthData() {
        return loginContextExtractor.loadLoginUserJwtAuthData();
    }

    /**
     * 从指定应用注销
     *
     * @param appKey        应用键
     * @param mutexTypeEnum 登录互斥类型
     */
    protected void logout(String appKey, MutexTypeEnum mutexTypeEnum) {
        if (loginContextExtractor.isJwtEnabled() && loginContextExtractor.isAuthenticated()) {
            JwtUser jwtUser = loginContextExtractor.loadLoginUser();
            String accessTokenId = loginContextExtractor.loadTokenId();
            ChannelEnum channel = mutexTypeEnum.isIgnoreChannel() ? ChannelEnum.IGNORE : jwtUser.getChannel();
            jwtSecurityProcessor.logout(appKey, channel, jwtUser.getType(), jwtUser.getId(), accessTokenId);
        }
        SecurityContextHolder.clearContext();
    }

}
