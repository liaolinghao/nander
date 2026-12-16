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
package wang.bigbird.domain.framework.server.core.domain.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import wang.bigbird.domain.framework.core.base.enums.AuthPrincipalTypeEnum;
import wang.bigbird.domain.framework.core.base.enums.ChannelEnum;
import wang.bigbird.domain.framework.core.base.enums.DeviceScreenTypeEnum;

import java.io.Serializable;

/**
 * 操作者信息
 *
 * @author Bigbird
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Operator implements Serializable {

    private String appKey;

    private Long tenantId;

    private Long operatorId;

    private ChannelEnum channelEnum;

    private DeviceScreenTypeEnum deviceScreenTypeEnum;

    private String type;

    public boolean isUser() {
        return AuthPrincipalTypeEnum.USER == AuthPrincipalTypeEnum.getInstanceByCode(type);
    }

    public boolean isDevice() {
        return AuthPrincipalTypeEnum.DEVICE == AuthPrincipalTypeEnum.getInstanceByCode(type);
    }

    public boolean isClient() {
        return AuthPrincipalTypeEnum.CLIENT == AuthPrincipalTypeEnum.getInstanceByCode(type);
    }

}
