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
import wang.bigbird.domain.framework.server.core.domain.pojo.Operator;
import wang.bigbird.domain.framework.server.core.support.holder.OperatorContextHolder;
import wang.bigbird.domain.framework.server.web.auth.support.extractor.LoginContextExtractor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 操作者信息自动组装器
 *
 * @author Bigbird
 */
@Slf4j
@Component
public class OperatorContextInterceptor implements HandlerInterceptor {

    private static final String HEADER_APP_KEY = "AppKey";

    private final LoginContextExtractor loginContextExtractor;

    public OperatorContextInterceptor(LoginContextExtractor extractor) {
        this.loginContextExtractor = extractor;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String appKey = request.getHeader(HEADER_APP_KEY);
        Operator operator = new Operator(
                appKey,
                loginContextExtractor.loadTenantId(),
                loginContextExtractor.loadAuthId(),
                loginContextExtractor.loadLoginChannel(),
                loginContextExtractor.loadLoginDeviceScreenType(),
                loginContextExtractor.loadJwtAuthType()
        );
        OperatorContextHolder.set(operator);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 必须清理，防止线程池复用导致上下文串号
        OperatorContextHolder.clear();
    }

}
