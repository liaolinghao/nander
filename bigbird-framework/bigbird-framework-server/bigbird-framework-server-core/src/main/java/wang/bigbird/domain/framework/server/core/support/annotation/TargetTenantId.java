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
 * 标记方法参数为待校验的目标数据归属租户标识
 * <p>
 * 用编译期注解承载参数身份，避免运行时依赖 '-parameters' 反射参数名。
 *
 * @author Bigbird
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface TargetTenantId {

    /**
     * 需与 DataScopeCheck#tenantIdParam() 一致，单目标场景可留空
     */
    String value() default "";

}
