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
package wang.bigbird.domain.framework.server.rpc.core.support.filter;

import org.apache.commons.lang3.StringUtils;
import org.apache.dubbo.common.constants.CommonConstants;
import org.apache.dubbo.common.extension.Activate;
import org.apache.dubbo.rpc.*;
import wang.bigbird.domain.framework.core.base.util.JsonUtils;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.core.support.holder.OperatorContextHolder;

/**
 * 组装操作者信息过滤器
 * 在执行真正的RPC业务前，将操作者信息设置到上下文环境中
 *
 * @author Bigbird
 */
@Activate(group = CommonConstants.PROVIDER)
public class OperatorContextFilter implements Filter {

    @Override
    public Result invoke(Invoker<?> invoker, Invocation invocation) throws RpcException {
        try {
            // 关键：从 invocation 读取，而非 RpcContext.getContext()，避免附件透传污染
            String operator = invocation.getAttachment(Operator.class.getSimpleName());
            if (StringUtils.isNotBlank(operator)) {
                OperatorContextHolder.set(JsonUtils.json2Object(operator, Operator.class));
            }
            // 继续执行后续 Filter 和业务逻辑
            return invoker.invoke(invocation);
        } finally {
            // 必须清理 ThreadLocal，防止线程池复用导致上下文串号
            OperatorContextHolder.clear();
        }
    }

}
