package com.mark2.hrms.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationMdcFilter extends OncePerRequestFilter {

    public static final String HEADER_CORRELATION_ID = "X-Correlation-Id";
    public static final String HEADER_REQUEST_ID = "X-Request-Id";

    public static final String MDC_CORRELATION_ID = "correlationId";
    public static final String MDC_COMPANY_ID = "companyId";
    public static final String MDC_USER_ID = "userId";
    public static final String MDC_METHOD = "method";
    public static final String MDC_PATH = "path";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String correlationId = request.getHeader(HEADER_CORRELATION_ID);
            if (!StringUtils.hasText(correlationId)) {
                correlationId = request.getHeader(HEADER_REQUEST_ID);
            }
            if (!StringUtils.hasText(correlationId)) {
                correlationId = UUID.randomUUID().toString();
            } else {
                correlationId = correlationId.trim();
            }

            MDC.put(MDC_CORRELATION_ID, correlationId);
            MDC.put(MDC_METHOD, request.getMethod());
            MDC.put(MDC_PATH, request.getRequestURI());

            String companyId = firstNonBlank(request.getHeader("X-Company-Id"), request.getHeader("X-COMPANY-ID"));
            if (StringUtils.hasText(companyId)) {
                MDC.put(MDC_COMPANY_ID, companyId.trim());
            }
            String userId = firstNonBlank(request.getHeader("X-User-Id"), request.getHeader("X-USER-ID"));
            if (StringUtils.hasText(userId)) {
                MDC.put(MDC_USER_ID, userId.trim());
            }

            response.setHeader(HEADER_CORRELATION_ID, correlationId);
            filterChain.doFilter(request, response);
        } finally {
            MDC.clear();
        }
    }

    private String firstNonBlank(String a, String b) {
        if (StringUtils.hasText(a)) return a;
        if (StringUtils.hasText(b)) return b;
        return null;
    }
}
