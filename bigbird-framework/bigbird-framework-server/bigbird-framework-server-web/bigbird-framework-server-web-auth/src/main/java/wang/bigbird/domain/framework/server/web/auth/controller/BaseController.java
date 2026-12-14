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
import wang.bigbird.domain.framework.core.base.enums.ChannelEnum;
import wang.bigbird.domain.framework.core.base.enums.DeviceScreenTypeEnum;
import wang.bigbird.domain.framework.server.web.auth.base.enums.MutexTypeEnum;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.JwtAuthData;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtOrg;
import wang.bigbird.domain.framework.server.web.auth.domain.pojo.user.JwtRole;
import wang.bigbird.domain.framework.server.web.auth.support.extractor.LoginContextExtractor;
import wang.bigbird.domain.framework.server.web.auth.support.processor.JwtSecurityProcessor;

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
     * 获取登录实体权限基础数据
     *
     * @return 登录实体权限基础数据
     */
    protected JwtAuthData loadJwtAuthData() {
        return loginContextExtractor.loadJwtAuthData();
    }

    /**
     * 获取当前登录Access Token ID
     *
     * @return 当前登录Access Token ID
     */
    protected String loadTokenId() {
        return loginContextExtractor.loadTokenId();
    }

    /**
     * 获取当前认证实体ID
     *
     * @return 认证实体ID
     */
    protected Long loadAuthId() {
        return loginContextExtractor.loadAuthId();
    }

    /**
     * 获取当前认证实体所属租户ID
     *
     * @return 认证实体所属租户ID
     */
    protected Long loadTenantId() {
        return loginContextExtractor.loadTenantId();
    }

    /**
     * 获取登录渠道
     *
     * @return 登录渠道
     */
    protected ChannelEnum loadLoginChannel() {
        return loginContextExtractor.loadLoginChannel();
    }

    /**
     * 获取登录设备屏幕类型
     *
     * @return 登录设备屏幕类型
     */
    protected DeviceScreenTypeEnum loadLoginDeviceScreenType() {
        return loginContextExtractor.loadLoginDeviceScreenType();
    }

    /**
     * 获取登录用户基本信息
     *
     * @return 登录用户基本信息
     */
    protected Map<String, Object> loadLoginUserBasicInfo() {
        return loginContextExtractor.loadLoginUserBasicInfo();
    }

    /**
     * 获取登录用户组织
     *
     * @return 登录用户组织
     */
    protected List<JwtOrg> loadLoginUserOrg() {
        return loginContextExtractor.loadLoginUserOrg();
    }

    /**
     * 获取登录用户角色
     *
     * @return 登录用户角色
     */
    protected List<JwtRole> loadLoginUserRole() {
        return loginContextExtractor.loadLoginUserRole();
    }

    /**
     * 从指定应用注销
     *
     * @param appKey        应用键
     * @param mutexTypeEnum 登录互斥类型
     */
    protected void logout(String appKey, MutexTypeEnum mutexTypeEnum) {
        if (loginContextExtractor.isAuthenticated()) {
            JwtAuthData jwtAuthData = loginContextExtractor.loadJwtAuthData();
            String accessTokenId = loginContextExtractor.loadTokenId();
            ChannelEnum channel = mutexTypeEnum.isIgnoreChannel() ? ChannelEnum.IGNORE : jwtAuthData.getChannel();
            jwtSecurityProcessor.logout(appKey, channel, jwtAuthData.getType(), jwtAuthData.getId(), accessTokenId);
        }
        SecurityContextHolder.clearContext();
    }

}
