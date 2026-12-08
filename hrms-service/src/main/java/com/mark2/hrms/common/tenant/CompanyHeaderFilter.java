package com.mark2.hrms.common.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class CompanyHeaderFilter extends OncePerRequestFilter {

    public static final String HEADER_COMPANY_ID = "X-COMPANY-ID";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String rawCompanyId = request.getHeader(HEADER_COMPANY_ID);
            if (!StringUtils.hasText(rawCompanyId)) {
                rawCompanyId = request.getHeader("X-Company-Id");
            }
            if (StringUtils.hasText(rawCompanyId)) {
                CompanyContextHolder.setCompanyId(UUID.fromString(rawCompanyId.trim()));
            }
            filterChain.doFilter(request, response);
        } finally {
            CompanyContextHolder.clear();
        }
    }
}
