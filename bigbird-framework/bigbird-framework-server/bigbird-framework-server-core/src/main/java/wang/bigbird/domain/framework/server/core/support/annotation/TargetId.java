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
package wang.bigbird.domain.framework.server.core.support.annotation;

import java.lang.annotation.*;

/**
 * 标记方法参数为待校验的目标数据资源标识
 * <p>
 * 用编译期注解承载参数身份，避免运行时依赖 '-parameters' 反射参数名。
 *
 * @author Bigbird
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface TargetId {

    /**
     * 目标参数标识，需与 {@link DataScopeCheck#idParam()} 保持一致，
     * 以支持一个方法配置多个DataScopeCheck注解时，
     * 区分每个DataScopeCheck注解获取哪个TargetId注解标识的参数，
     * 单目标参数场景两处均可留空。
     */
    String value() default "";

}
