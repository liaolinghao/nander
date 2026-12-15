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
package wang.bigbird.domain.framework.server.core.support.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.stereotype.Component;
import wang.bigbird.domain.framework.core.base.util.CollectionUtils;
import wang.bigbird.domain.framework.core.base.util.StringUtils;
import wang.bigbird.domain.framework.server.core.base.enums.ResourceTypeEnum;
import wang.bigbird.domain.framework.server.core.base.util.OperatorUtils;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.core.exception.BusinessException;
import wang.bigbird.domain.framework.server.core.support.annotation.DataScopeCheck;
import wang.bigbird.domain.framework.server.core.support.annotation.TargetAppKey;
import wang.bigbird.domain.framework.server.core.support.annotation.TargetId;
import wang.bigbird.domain.framework.server.core.support.annotation.TargetTenantId;
import wang.bigbird.domain.framework.server.core.support.holder.OperatorContextHolder;
import wang.bigbird.domain.framework.server.core.support.response.IBaseResponseStatus;
import wang.bigbird.domain.framework.server.core.support.validator.IDataScopeValidator;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 数据范围校验切面
 * <p>
 * 目标参数通过参数级 {@link TargetAppKey}，{@link TargetTenantId}，{@link TargetId} 注解定位，不依赖 '-parameters' 编译选项。
 * 注解元信息按 Method 缓存，运行期不做参数名反射解析。
 *
 * @author Bigbird
 */
@Aspect
@Component
public class DataScopeAop {

    /**
     * 无状态、线程安全，静态复用即可
     */
    private static final ParameterNameDiscoverer PARAM_NAME_DISCOVERER =
            new DefaultParameterNameDiscoverer();

    private final Map<ResourceTypeEnum, IDataScopeValidator> validatorMap;

    /**
     * Method -> 解析后的注解元信息；无注解的方法不缓存
     */
    private final Map<Method, AnnotationMeta> metaCache = new ConcurrentHashMap<>();

    public DataScopeAop(List<IDataScopeValidator> validators) {
        this.validatorMap = CollectionUtils.toMapByKey(validators, IDataScopeValidator::type);
    }

    /**
     * 单个注解与容器注解都要拦截：可重复注解编译后，多注解方法上只剩容器注解。
     */
    @Around("@annotation(wang.bigbird.domain.framework.server.core.support.annotation.DataScopeCheck) "
            + "|| @annotation(wang.bigbird.domain.framework.server.core.support.annotation.DataScopeChecks)")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        Method method = signature.getMethod();
        AnnotationMeta meta = metaCache.computeIfAbsent(method, this::buildMeta);
        if (meta == null) {
            return pjp.proceed();
        }
        Operator operator = OperatorContextHolder.get();
        if (!OperatorUtils.isComplete(operator)) {
            // 上下文缺失时放行，兼容内部调用、定时任务等不带上下文的场景。
            // 若希望严格拒绝，把这里改为抛 BusinessException 即可。
            return pjp.proceed();
        }
        Object[] args = pjp.getArgs();
        for (DataScopeCheck check : meta.checks) {
            IDataScopeValidator validator = validatorMap.get(check.type());
            if (validator == null) {
                throw new IllegalStateException(
                        "No ScopeValidator registered for resource type " + check.type());
            }
            String appKey = resolveAppKey(args, meta, check);
            Long tenantId = resolveTenantId(args, meta, check);
            Set<Long> targetIds = resolveTargetIds(args, meta, check);
            if (!validator.inScope(operator, appKey, tenantId, targetIds)) {
                throw BusinessException.of(
                        IBaseResponseStatus.FORBIDDEN_TO_OPERATION.getCode(),
                        check.message());
            }
        }
        return pjp.proceed();
    }

    /**
     * 提取方法中的目标数据归属应用标识值
     */
    private String resolveAppKey(Object[] args, AnnotationMeta meta, DataScopeCheck check) {
        Integer index = resolveParamIndex(
                check.appKeyParam(), meta.appKeyIndex, "@TargetAppKey", "appKey",
                meta.annotationMethod);
        if (index == null) {
            throw new IllegalStateException(
                    "No @TargetAppKey(\"" + check.idParam() + "\") found on parameters of "
                            + describe(meta.annotationMethod));
        }
        if (index >= args.length) {
            throw new IllegalStateException(
                    "Resolved @TargetAppKey parameter index " + index + " out of bounds for "
                            + describe(meta.annotationMethod) + ", args length " + args.length);
        }
        Object raw = args[index];
        return raw == null ? null : raw.toString();
    }

    /**
     * 提取方法中的目标数据归属租户标识值
     */
    private Long resolveTenantId(Object[] args, AnnotationMeta meta, DataScopeCheck check) {
        Integer index = resolveParamIndex(
                check.tenantIdParam(), meta.tenantIdIndex, "@TargetTenantId", "tenantId",
                meta.annotationMethod);
        if (index == null) {
            throw new IllegalStateException(
                    "No @TargetTenantId(\"" + check.idParam() + "\") found on parameters of "
                            + describe(meta.annotationMethod));
        }
        if (index >= args.length) {
            throw new IllegalStateException(
                    "Resolved @TargetTenantId parameter index " + index + " out of bounds for "
                            + describe(meta.annotationMethod) + ", args length " + args.length);
        }
        Object raw = args[index];
        return raw == null ? null : toLong(raw, meta.annotationMethod, check.tenantIdParam());
    }

    /**
     * 按方法参数名查找索引
     * 无参数名信息（未开启 -parameters 且无调试信息）时返回 null。
     *
     * @param paramName
     * @param method
     * @return
     */
    private Integer resolveByParamName(String paramName, Method method) {
        String[] names = PARAM_NAME_DISCOVERER.getParameterNames(method);
        if (names == null) {
            return null;
        }
        for (int i = 0; i < names.length; i++) {
            if (paramName.equals(names[i])) {
                return i;
            }
        }
        return null;
    }

    /**
     * 参数索引解析规则：
     * 1. 注解上显式配置了 paramName → 精确匹配；找不到直接抛异常（配置错误）
     * 2. 未配置 paramName：
     * - 参数注解只有 1 个 → 自动采用唯一的那个（无论其 value 是什么）
     * - 参数注解有多个 → 抛异常，提示必须通过 paramName 区分
     * - 没有对应注解 → 采用默认参数名称
     */
    private Integer resolveParamIndex(String paramName,
                                      Map<String, Integer> indexMap,
                                      String annName,
                                      String defaultParamName,
                                      Method method) {
        if (StringUtils.isNotBlank(paramName)) {
            Integer idx = indexMap.get(paramName);
            if (idx == null) {
                throw new IllegalStateException(
                        "No " + annName + "(\"" + paramName + "\") found on parameters of "
                                + describe(method));
            }
            return idx;
        }
        if (CollectionUtils.isNotEmpty(indexMap)) {
            if (indexMap.size() > 1) {
                throw new IllegalStateException(
                        "Multiple " + annName + " parameters exist on " + describe(method)
                                + ", but DataScopeCheck has empty param name; please specify param name");
            }
            return indexMap.values().iterator().next();
        }
        return resolveByParamName(defaultParamName, method);
    }

    /**
     * 提取方法中的目标数据资源标识值
     */
    private Set<Long> resolveTargetIds(Object[] args, AnnotationMeta meta, DataScopeCheck check) {
        Integer index = meta.idIndex.get(check.idParam());
        if (index == null) {
            throw new IllegalStateException(
                    "No @TargetId(\"" + check.idParam() + "\") found on parameters of "
                            + describe(meta.annotationMethod));
        }
        if (index >= args.length) {
            throw new IllegalStateException(
                    "Resolved @TargetId parameter index " + index + " out of bounds for "
                            + describe(meta.annotationMethod) + ", args length " + args.length);
        }
        return toTargetIds(args[index], meta.annotationMethod, check.idParam());
    }

    private Set<Long> toTargetIds(Object raw, Method method, String paramName) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Collection)) {
            return Collections.singleton(toLong(raw, method, paramName));
        }
        Collection<?> coll = (Collection<?>) raw;
        if (coll.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> ids = new LinkedHashSet<>(coll.size());
        for (Object item : coll) {
            if (item == null) {
                continue;
            }
            ids.add(toLong(item, method, paramName));
        }
        return ids;
    }

    private Long toLong(Object raw, Method method, String paramName) {
        if (raw instanceof Long) {
            return (Long) raw;
        }
        if (raw instanceof Number) {
            return ((Number) raw).longValue();
        }
        if (raw instanceof String) {
            String s = ((String) raw).trim();
            try {
                return Long.valueOf(s);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Invalid target string '" + s + "' (param '" + paramName
                                + "' in " + method.getName() + ")", e);
            }
        }
        throw new IllegalArgumentException(
                "Unsupported target type: " + raw.getClass().getName()
                        + " (param '" + paramName + "' in " + method.getName() + ")");
    }

    private String describe(Method method) {
        return method.getName() + Arrays.toString(method.getParameterTypes());
    }

    /**
     * 构建方法级注解元信息。
     * 先确定承载 {@link DataScopeCheck} 的 Method，再用同一个 Method 解析
     * {@link TargetAppKey}，{@link TargetTenantId}，{@link TargetId}，
     * 保证方法注解与参数注解来源一致，避免接口/实现注解不同步导致的漏配。
     */
    private AnnotationMeta buildMeta(Method implMethod) {
        Method annotationMethod = resolveAnnotationMethod(implMethod);
        if (annotationMethod == null) {
            return null;
        }
        DataScopeCheck[] checks = annotationMethod.getAnnotationsByType(DataScopeCheck.class);
        if (checks.length == 0) {
            return null;
        }
        Arrays.sort(checks, Comparator.comparingInt(DataScopeCheck::order));
        ParamIndexes indexes = buildParamIndexes(annotationMethod);
        return new AnnotationMeta(annotationMethod, checks, indexes);
    }

    /**
     * 确定承载 {@link DataScopeCheck} 的 Method。
     * 优先实现类方法，其次回查接口方法（CGLIB 代理到实现类时，实现类方法拿不到接口注解）。
     * <p>
     * 只查一层接口；若注解标在父接口上，需改用
     * {@code ClassUtils.getAllInterfacesForClass} 遍历。
     */
    private Method resolveAnnotationMethod(Method implMethod) {
        if (implMethod.getAnnotationsByType(DataScopeCheck.class).length > 0) {
            return implMethod;
        }
        for (Class<?> itf : implMethod.getDeclaringClass().getInterfaces()) {
            try {
                Method itfMethod = itf.getMethod(implMethod.getName(), implMethod.getParameterTypes());
                if (itfMethod.getAnnotationsByType(DataScopeCheck.class).length > 0) {
                    return itfMethod;
                }
            } catch (NoSuchMethodException ignored) {
                // 继续找下一个接口
            }
        }
        return null;
    }

    /**
     * 解析方法，提取出数据范围权限校验相关的参数对应的索引位置
     *
     * @param method
     * @return
     */
    private ParamIndexes buildParamIndexes(Method method) {
        Annotation[][] paramAns = method.getParameterAnnotations();
        Map<String, Integer> idIndex = new HashMap<>();
        Map<String, Integer> appKeyIndex = new HashMap<>();
        Map<String, Integer> tenantIdIndex = new HashMap<>();
        for (int i = 0; i < paramAns.length; i++) {
            for (Annotation ann : paramAns[i]) {
                if (ann instanceof TargetId) {
                    putUnique(idIndex, ((TargetId) ann).value(), i, "@TargetId", method);
                } else if (ann instanceof TargetAppKey) {
                    putUnique(appKeyIndex, ((TargetAppKey) ann).value(), i, "@TargetAppKey", method);
                } else if (ann instanceof TargetTenantId) {
                    putUnique(tenantIdIndex, ((TargetTenantId) ann).value(), i, "@TargetTenantId", method);
                }
            }
        }
        return new ParamIndexes(idIndex, appKeyIndex, tenantIdIndex);
    }

    /**
     * 将方法中相关注解对应的参数位置存放到相应的MAP中，
     * 如果发现同一类注解配置的参数名称重复则认为状态非法
     *
     * @param map
     * @param key
     * @param index
     * @param annName
     * @param method
     */
    private void putUnique(Map<String, Integer> map, String key, int index, String annName, Method method) {
        Integer old = map.put(key, index);
        if (old != null) {
            throw new IllegalStateException(
                    "Duplicate " + annName + "(\"" + key + "\") on parameters "
                            + old + " and " + index + " of " + method.getName());
        }
    }

    private static final class ParamIndexes {
        private final Map<String, Integer> idIndex;
        private final Map<String, Integer> appKeyIndex;
        private final Map<String, Integer> tenantIdIndex;

        private ParamIndexes(Map<String, Integer> idIndex,
                             Map<String, Integer> appKeyIndex,
                             Map<String, Integer> tenantIdIndex) {
            this.idIndex = idIndex;
            this.appKeyIndex = appKeyIndex;
            this.tenantIdIndex = tenantIdIndex;
        }
    }

    /**
     * 单个方法的注解元信息，构建后只读。
     */
    private static final class AnnotationMeta {

        /**
         * 承载注解的 Method，同时用于错误定位
         */
        private final Method annotationMethod;

        /**
         * 已按 order 升序排序的校验配置
         */
        private final DataScopeCheck[] checks;

        private final Map<String, Integer> idIndex;

        private final Map<String, Integer> appKeyIndex;

        private final Map<String, Integer> tenantIdIndex;

        private AnnotationMeta(Method annotationMethod,
                               DataScopeCheck[] checks,
                               ParamIndexes indexes) {
            this.annotationMethod = annotationMethod;
            this.checks = checks;
            this.idIndex = indexes.idIndex;
            this.appKeyIndex = indexes.appKeyIndex;
            this.tenantIdIndex = indexes.tenantIdIndex;
        }

    }

}
