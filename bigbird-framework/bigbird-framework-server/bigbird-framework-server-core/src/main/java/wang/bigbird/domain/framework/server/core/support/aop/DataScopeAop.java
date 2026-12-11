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

import com.google.common.collect.Maps;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import wang.bigbird.domain.framework.core.base.util.CollectionUtils;
import wang.bigbird.domain.framework.server.core.base.enums.ResourceTypeEnum;
import wang.bigbird.domain.framework.server.core.base.util.OperatorUtils;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.core.exception.BusinessException;
import wang.bigbird.domain.framework.server.core.support.annotation.DataScopeCheck;
import wang.bigbird.domain.framework.server.core.support.annotation.TargetId;
import wang.bigbird.domain.framework.server.core.support.response.IBaseResponseStatus;
import wang.bigbird.domain.framework.server.core.support.validator.IDataScopeValidator;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 数据范围校验切面
 * <p>
 * 目标参数通过参数级 {@link TargetId} 注解定位，不依赖 '-parameters' 编译选项。
 * 注解元信息按 Method 缓存，运行期不做参数名反射解析。
 *
 * @author Bigbird
 */
@Aspect
@Component
public class DataScopeAop {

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
        Object[] args = pjp.getArgs();
        Operator operator = findContext(args);
        if (!OperatorUtils.isComplete(operator)) {
            // 上下文缺失时放行，兼容内部调用、定时任务等不带上下文的场景。
            // 若希望严格拒绝，把这里改为抛 BusinessException 即可。
            return pjp.proceed();
        }
        for (DataScopeCheck check : meta.checks) {
            IDataScopeValidator validator = validatorMap.get(check.type());
            if (validator == null) {
                throw new IllegalStateException(
                        "No ScopeValidator registered for resource type " + check.type());
            }
            Integer index = meta.targetIdIndex.get(check.idParam());
            if (index == null) {
                throw new IllegalStateException(
                        "No @TargetId(\"" + check.idParam() + "\") found on parameters of "
                                + meta.annotationMethod.getName()
                                + Arrays.toString(meta.annotationMethod.getParameterTypes()));
            }
            if (index >= args.length) {
                throw new IllegalStateException(
                        "Resolved parameter index " + index + " out of bounds for "
                                + meta.annotationMethod.getName()
                                + ", args length " + args.length);
            }
            Object raw = args[index];
            Set<Long> targetIds = toTargetIds(raw, meta.annotationMethod, check.idParam());
            if (!validator.inScope(operator, targetIds)) {
                throw BusinessException.of(
                        IBaseResponseStatus.FORBIDDEN_TO_OPERATION.getCode(),
                        check.message());
            }
        }
        return pjp.proceed();
    }

    /**
     * 构建方法级注解元信息。
     * 先确定承载 {@link DataScopeCheck} 的 Method，再用同一个 Method 解析 {@link TargetId}，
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
        // getAnnotationsByType 返回新数组，排序安全
        Arrays.sort(checks, Comparator.comparingInt(DataScopeCheck::order));
        Map<String, Integer> targetIdIndex = buildTargetIdIndex(annotationMethod);
        return new AnnotationMeta(annotationMethod, checks, targetIdIndex);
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
     * 构建 {@code @TargetId.value() -> 参数索引} 映射。
     * 同一 Method 内同一标识出现多次视为配置错误，直接抛出异常。
     */
    private Map<String, Integer> buildTargetIdIndex(Method method) {
        Annotation[][] paramAns = method.getParameterAnnotations();
        Map<String, Integer> map = Maps.newHashMapWithExpectedSize(paramAns.length);
        for (int i = 0; i < paramAns.length; i++) {
            for (Annotation ann : paramAns[i]) {
                if (ann instanceof TargetId) {
                    String key = ((TargetId) ann).value();
                    Integer old = map.put(key, i);
                    if (old != null) {
                        throw new IllegalStateException(
                                "Duplicate @TargetId(\"" + key + "\") on parameters "
                                        + old + " and " + i + " of " + method.getName());
                    }
                }
            }
        }
        return map;
    }

    private Operator findContext(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof Operator) {
                return (Operator) arg;
            }
        }
        return null;
    }

    private Set<Long> toTargetIds(Object raw, Method method, String paramName) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Collection)) {
            return Collections.singleton(toTargetId(raw, method, paramName));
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
            ids.add(toTargetId(item, method, paramName));
        }
        return ids;
    }

    private Long toTargetId(Object raw, Method method, String paramName) {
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
                        "Invalid target id string '" + s + "' (param '" + paramName
                                + "' in " + method.getName() + ")", e);
            }
        }
        throw new IllegalArgumentException(
                "Unsupported target id type: " + raw.getClass().getName()
                        + " (param '" + paramName + "' in " + method.getName() + ")");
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

        /**
         * {@code @TargetId.value() -> 参数索引}
         */
        private final Map<String, Integer> targetIdIndex;

        private AnnotationMeta(Method annotationMethod,
                               DataScopeCheck[] checks,
                               Map<String, Integer> targetIdIndex) {
            this.annotationMethod = annotationMethod;
            this.checks = checks;
            this.targetIdIndex = targetIdIndex;
        }

    }

}
