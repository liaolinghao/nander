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

import org.apache.dubbo.common.constants.CommonConstants;
import org.apache.dubbo.common.extension.Activate;
import org.apache.dubbo.rpc.*;
import wang.bigbird.domain.framework.core.base.util.JsonUtils;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.core.support.holder.OperatorContextHolder;

/**
 * 传递操作者信息过滤器
 * 在发起真正的RPC调用前，将操作者信息设置到上下文环境中
 *
 * @author Bigbird
 */
@Activate(group = CommonConstants.CONSUMER)
public class OperatorConsumerFilter implements Filter {

    @Override
    public Result invoke(Invoker<?> invoker, Invocation invocation) throws RpcException {
        // 从 ThreadLocal 中取出当前操作者（由 Web 层拦截器预先填充）
        Operator operator = OperatorContextHolder.get();
        if (operator != null) {
            // 关键：使用 invocation.setAttachment，而非 RpcContext
            invocation.setAttachment(Operator.class.getSimpleName(), JsonUtils.object2Json(operator));
        }
        return invoker.invoke(invocation);
    }

}
