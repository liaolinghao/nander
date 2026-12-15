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
package wang.bigbird.domain.framework.server.core.support.validator;

import wang.bigbird.domain.framework.server.core.base.enums.ResourceTypeEnum;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;

import java.util.Set;

/**
 * 数据范围校验器
 *
 * @author Bigbird
 */
public interface IDataScopeValidator {

    /**
     * 数据范围校验对应的数据资源类型
     *
     * @return 数据资源类型
     */
    ResourceTypeEnum type();

    /**
     * 判断目标数据是否在操作者权限范围内
     *
     * @param operator  操作者信息
     * @param appKey    应用键
     * @param tenantId  租户ID
     * @param targetIds 目标数据资源ID集合
     * @return 目标数据是否在操作者权限范围内
     */
    boolean inScope(Operator operator, String appKey, Long tenantId, Set<Long> targetIds);

    /**
     * 检查目标数据是否在操作者权限范围内，如果不在权限范围内就抛出异常
     *
     * @param operator  操作者信息
     * @param appKey    应用键
     * @param tenantId  租户ID
     * @param targetObj 目标数据
     */
    void checkScope(Operator operator, String appKey, Long tenantId, Object targetObj);

}
