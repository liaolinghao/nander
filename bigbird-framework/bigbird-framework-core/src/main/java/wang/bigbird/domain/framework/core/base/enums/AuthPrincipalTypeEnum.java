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
package wang.bigbird.domain.framework.core.base.enums;

import com.fasterxml.jackson.annotation.JsonEnumDefaultValue;
import wang.bigbird.domain.framework.core.base.util.enums.ValuedEnum;

/**
 * 认证实体类型
 *
 * @author Bigbird
 */
public enum AuthPrincipalTypeEnum implements ValuedEnum<String> {

    USER("user", "用户"),
    DEVICE("device", "设备"),
    CLIENT("client", "应用"),
    @JsonEnumDefaultValue
    UNKNOWN("unknown", "未知类型");

    private String code;
    private String desc;

    AuthPrincipalTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /**
     * 获取认证实体类型枚举对象
     *
     * @param code 认证实体类型代码
     * @return 认证实体类型枚举对象
     */
    public static AuthPrincipalTypeEnum getInstanceByCode(String code) {
        for (AuthPrincipalTypeEnum apt : AuthPrincipalTypeEnum.values()) {
            if (apt.code.equalsIgnoreCase(code)) {
                return apt;
            }
        }
        return UNKNOWN;
    }

    @Override
    public String value() {
        return code;
    }

    /**
     * 作为RPC接口参数，序列化需要利用该方法
     *
     * @return
     */
    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

}
