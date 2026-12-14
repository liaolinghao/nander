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
package wang.bigbird.domain.framework.server.web.auth.support.resolver;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.web.auth.support.annotation.OperatorContext;
import wang.bigbird.domain.framework.server.web.auth.support.extractor.LoginContextExtractor;

/**
 * 操作者信息自动组装器
 *
 * @author Bigbird
 */
@Slf4j
public class OperatorContextResolver implements HandlerMethodArgumentResolver {

    private static final String HEADER_APP_KEY = "AppKey";

    private final LoginContextExtractor loginContextExtractor;

    public OperatorContextResolver(LoginContextExtractor loginContextExtractor) {
        this.loginContextExtractor = loginContextExtractor;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        boolean hasAnnotation = parameter.getMethod().isAnnotationPresent(OperatorContext.class) || parameter.hasParameterAnnotation(OperatorContext.class);
        return hasAnnotation
                && Operator.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer, NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String appKey = webRequest.getHeader(HEADER_APP_KEY);
        return new Operator(appKey, loginContextExtractor.loadTenantId(), loginContextExtractor.loadAuthId(), loginContextExtractor.loadLoginChannel(), loginContextExtractor.loadLoginDeviceScreenType(),loginContextExtractor.loadJwtAuthType());
    }

}
