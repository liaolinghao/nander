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
package wang.bigbird.domain.framework.server.core.support.holder;

import com.alibaba.ttl.TransmittableThreadLocal;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;

/**
 * 操作者上下文持有器
 *
 * @author Bigbird
 */
public class OperatorContextHolder {

    private static final TransmittableThreadLocal<Operator> HOLDER = new TransmittableThreadLocal<>();

    public static void set(Operator operator) {
        HOLDER.set(operator);
    }

    public static Operator get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

}
