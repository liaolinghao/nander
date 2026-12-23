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
package wang.bigbird.domain.framework.server.web.auth.support.interceptor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import wang.bigbird.domain.framework.core.base.enums.AuthPrincipalTypeEnum;
import wang.bigbird.domain.framework.core.base.util.CollectionUtils;
import wang.bigbird.domain.framework.core.base.util.ObjectUtils;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.core.support.holder.OperatorContextHolder;
import wang.bigbird.domain.framework.server.web.auth.support.extractor.LoginContextExtractor;
import wang.bigbird.domain.framework.server.web.core.support.filter.CachedHttpServletRequestWrapper;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Map;

/**
 * 操作者信息自动组装器
 *
 * @author Bigbird
 */
@Slf4j
@Component
public class OperatorContextInterceptor implements HandlerInterceptor {

    private static final String HEADER_APP_KEY = "AppKey";

    private static final String TENANT_ID = "tenantId";

    private static final String OPERATOR_ID = "operatorId";

    private static final String TENANT_ID_PATH = "tenant-id";

    private static final String OPERATOR_ID_PATH = "operator-id";

    private final LoginContextExtractor loginContextExtractor;

    public OperatorContextInterceptor(LoginContextExtractor extractor) {
        this.loginContextExtractor = extractor;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String appKey = request.getHeader(HEADER_APP_KEY);
        String type = loginContextExtractor.loadJwtAuthType();
        Operator operator = new Operator(
                appKey,
                null,
                null,
                loginContextExtractor.loadLoginChannel(),
                loginContextExtractor.loadLoginDeviceScreenType(),
                type);
        switch (AuthPrincipalTypeEnum.getInstanceByCode(type)) {
            case CLIENT:
                // 从接口参数中解析得到租户ID和操作者ID
                supplyOperatorFromParam(operator, request);
                break;
            case USER:
            default:
                // 从登录token中解析得到租户ID和用户ID
                operator.setTenantId(loginContextExtractor.loadTenantId());
                operator.setOperatorId(loginContextExtractor.loadAuthId());
        }
        OperatorContextHolder.set(operator);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 必须清理，防止线程池复用导致上下文串号
        OperatorContextHolder.clear();
    }

    private void supplyOperatorFromParam(Operator operator, HttpServletRequest request) {
        Long tenantId = null;
        Long operatorId = null;
        CachedHttpServletRequestWrapper requestWrapper = (CachedHttpServletRequestWrapper) request;
        // 先解密普通请求参数
        Map<String, String[]> parameterMap = requestWrapper.getParameterMap();
        if (CollectionUtils.isNotEmpty(parameterMap)) {
            for (String key : parameterMap.keySet()) {
                String[] values = parameterMap.get(key);
                if (ObjectUtils.isEmpty(values)) {
                    continue;
                }
                if (TENANT_ID.equalsIgnoreCase(key)) {
                    tenantId = Long.valueOf(values[0]);
                    continue;
                }
                if (OPERATOR_ID.equalsIgnoreCase(key)) {
                    operatorId = Long.valueOf(values[0]);
                    continue;
                }
                if (tenantId != null && operatorId != null) {
                    break;
                }
            }
        }
        if (tenantId != null && operatorId != null) {
            operator.setTenantId(tenantId);
            operator.setOperatorId(operatorId);
            return;
        }
        // 再解密路径参数
        Map<String, String> uriVariables = (Map<String, String>) request.getAttribute(
                HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE
        );
        if (CollectionUtils.isNotEmpty(uriVariables)) {
            for (Map.Entry<String, String> entry : uriVariables.entrySet()) {
                String paramName = entry.getKey();
                String paramValue = entry.getValue();
                if (TENANT_ID.equalsIgnoreCase(paramName) || TENANT_ID_PATH.equalsIgnoreCase(paramName)) {
                    tenantId = Long.valueOf(paramValue);
                    continue;
                }
                if (OPERATOR_ID.equalsIgnoreCase(paramName) || OPERATOR_ID_PATH.equalsIgnoreCase(paramName)) {
                    operatorId = Long.valueOf(paramValue);
                    continue;
                }
                if (tenantId != null && operatorId != null) {
                    break;
                }
            }
        }
        operator.setTenantId(tenantId);
        operator.setOperatorId(operatorId);
    }

}
