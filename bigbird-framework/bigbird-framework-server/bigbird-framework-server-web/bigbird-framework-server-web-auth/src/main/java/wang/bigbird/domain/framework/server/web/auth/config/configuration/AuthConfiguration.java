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
package wang.bigbird.domain.framework.server.web.auth.config.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import wang.bigbird.domain.framework.server.web.auth.support.extractor.LoginContextExtractor;
import wang.bigbird.domain.framework.server.web.auth.support.interceptor.OperatorContextInterceptor;
import wang.bigbird.domain.framework.server.web.auth.support.processor.JwtSecurityProcessor;
import wang.bigbird.domain.framework.server.web.auth.support.resolver.OperatorContextResolver;

import javax.annotation.Resource;
import java.util.List;

import static wang.bigbird.domain.framework.server.web.core.base.constant.WebCoreConstants.INTERCEPTOR_OPERATOR_ORDER;

/**
 * Auth配置
 *
 * @author Bigbird
 */
@Configuration
public class AuthConfiguration implements WebMvcConfigurer {

    @Resource
    private LoginContextExtractor loginContextExtractor;
    @Resource
    private JwtSecurityProcessor jwtSecurityProcessor;

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new OperatorContextResolver(loginContextExtractor));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new OperatorContextInterceptor(loginContextExtractor))
                .order(INTERCEPTOR_OPERATOR_ORDER)
                .addPathPatterns("/**")
                .excludePathPatterns(jwtSecurityProcessor.getWithoutJwtSecurityApi());
    }

}
