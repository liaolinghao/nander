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
package wang.bigbird.domain.framework.server.core.support.validator.impl;

import lombok.extern.slf4j.Slf4j;
import wang.bigbird.domain.framework.core.base.util.CollectionUtils;
import wang.bigbird.domain.framework.core.base.util.ObjectUtils;
import wang.bigbird.domain.framework.core.base.util.StringUtils;
import wang.bigbird.domain.framework.server.core.base.util.OperatorUtils;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.core.support.validator.IDataScopeValidator;

import java.util.Set;

/**
 * 抽象数据范围校验器
 *
 * @author Bigbird
 */
@Slf4j
public abstract class AbstractDataScopeValidator implements IDataScopeValidator {

    @Override
    public boolean inScope(Operator operator, String appKey, Long tenantId, Set<Long> targetIds) {
        if (!OperatorUtils.isComplete(operator)) {
            // 操作者信息不完整就放行
            return true;
        }
        if (StringUtils.isNotBlank(appKey) && !ObjectUtils.nullSafeEquals(appKey, operator.getAppKey())) {
            log.warn("DATA_SCOPE_DENIED appKey mismatch, operatorAppKey={}, targetAppKey={}",
                    operator.getAppKey(), appKey);
            return false;
        }
        if (tenantId != null && !ObjectUtils.nullSafeEquals(tenantId, operator.getTenantId())) {
            log.warn("DATA_SCOPE_DENIED tenantId mismatch，operatorTenantId={}, targetTenantId={}",
                    operator.getTenantId(), tenantId);
            return false;
        }
        if (CollectionUtils.isEmpty(targetIds)) {
            // 不存在目标数据标识
            return true;
        }
        return doInScope(operator, appKey, tenantId, targetIds);
    }

    @Override
    public void checkScope(Operator operator, String appKey, Long tenantId, Object targetObj) {
        if (targetObj == null) {
            return;
        }
        doCheckScope(operator, appKey, tenantId, targetObj);
    }

    protected abstract boolean doInScope(Operator operator, String appKey, Long tenantId, Set<Long> targetIds);

    protected abstract void doCheckScope(Operator operator, String appKey, Long tenantId, Object targetObj);

}
