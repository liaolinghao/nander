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


import wang.bigbird.domain.framework.server.core.base.enums.ResourceTypeEnum;

import java.lang.annotation.*;

/**
 * 数据范围校验注解
 * <p>
 * 目标参数通过参数级 {@link TargetAppKey}，{@link TargetTenantId}，{@link TargetId} 定位，不依赖 '-parameters' 编译选项。
 * 多个校验叠加时按 {@link #order()} 升序执行，任一失败立即中断。
 * <p>
 * 示例：
 * <p>
 * 单目标参数（两处都留空，天然匹配）
 *
 * @author Bigbird
 * @DataScopeCheck(type = ResourceTypeEnum.USER, message = "无权查看该用户密码状态")
 * boolean isNeedModifyPwd(@TargetAppKey String appKey, @TargetTenantId Long tenantId, @TargetId Long id);
 * <p>
 * 多目标参数（idParam 与 @TargetId.value 一一对应）：
 * @DataScopeCheck(type = ResourceTypeEnum.USER, idParam = "userId", order = 1,
 * message = "无权操作该用户")
 * @DataScopeCheck(type = ResourceTypeEnum.ORG,  idParam = "orgId",  order = 2,
 * message = "无权操作该组织")
 * void assignUserToOrg(@TargetAppKey String appKey, @TargetTenantId Long tenantId,
 * @TargetId("userId") Long userId,
 * @TargetId("orgId") Long orgId);
 * <p>
 * 多目标参数（
 * appKeyParam 与 @TargetAppKey.value；
 * tenantIdParam 与 @TargetTenantId.value；
 * idParam 与 @TargetId.value；
 * 一一对应）：
 * @DataScopeCheck(type = ResourceTypeEnum.USER, idParam = "userId",
 * appKeyParam = "userAppKey", tenantIdParam = "userTenantId",
 * order = 1, message = "无权操作该用户")
 * @DataScopeCheck(type = ResourceTypeEnum.ORG, idParam = "orgId",
 * appKeyParam = "orgAppKey", tenantIdParam = "orgTenantId",
 * order = 2, message = "无权操作该组织")
 * void assignUserToOrg(@TargetAppKey("userAppKey") String userAppKey,
 * @TargetTenantId("userTenantId") Long userTenantId,
 * @TargetId("userId") Long userId,
 * @TargetAppKey("orgAppKey") String orgAppKey,
 * @TargetTenantId("orgTenantId") Long orgTenantId,
 * @TargetId("orgId") Long orgId);
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Repeatable(DataScopeChecks.class)
public @interface DataScopeCheck {

    /**
     * 数据范围校验对应的数据资源类型
     * 决定路由到哪个 ScopeValidator
     *
     * @return
     */
    ResourceTypeEnum type();

    /**
     * 目标数据归属应用标识在方法参数中的名称，
     * 与 {@link TargetAppKey#value()} 匹配的标识，
     * 单目标参数时留空，
     * 多目标参数时必须与对应 {@code @TargetAppKey("xxx")} 一致，
     * 以便区分每个DataScopeCheck注解获取哪个TargetAppKey注解标识的参数
     */
    String appKeyParam() default "";

    /**
     * 目标数据归属租户标识在方法参数中的名称，
     * 与 {@link TargetTenantId#value()} 匹配的标识，
     * 单目标参数时留空，
     * 多目标参数时必须与对应 {@code @TargetTenantId("xxx")} 一致，
     * 以便区分每个DataScopeCheck注解获取哪个TargetTenantId注解标识的参数
     */
    String tenantIdParam() default "";

    /**
     * 待校验的目标数据资源标识在方法参数中的名称，
     * 与 {@link TargetId#value()} 匹配的标识，
     * 单目标参数时留空，
     * 多目标参数时必须与对应 {@code @TargetId("xxx")} 一致，
     * 以便区分每个DataScopeCheck注解获取哪个TargetId注解标识的参数
     */
    String idParam() default "";

    /**
     * 多个校验叠加时的执行顺序，值小优先
     */
    int order() default 0;

    /**
     * 校验失败时默认返回的提示
     *
     * @return
     */
    String message() default "无权操作目标资源";

}
