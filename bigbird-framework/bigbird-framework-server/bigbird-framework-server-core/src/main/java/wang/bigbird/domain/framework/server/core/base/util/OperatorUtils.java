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
package wang.bigbird.domain.framework.server.core.base.util;

import wang.bigbird.domain.framework.core.base.util.StringUtils;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;

/**
 * 操作者信息通用工具
 *
 * @author Bigbird
 */
public class OperatorUtils {

    /**
     * 判断操作者信息是否完整
     *
     * @param operator 操作者信息
     * @return 操作者信息是否完整
     */
    public static boolean isComplete(Operator operator) {
        if (operator == null) {
            return false;
        }
        String appKey = operator.getAppKey();
        Long tenantId = operator.getTenantId();
        Long operatorId = operator.getOperatorId();
        if (StringUtils.isBlank(appKey) || tenantId == null || operatorId == null) {
            return false;
        }
        return true;
    }

}
