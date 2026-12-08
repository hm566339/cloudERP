package com.mark2.hrms.common.tenant;

import java.util.UUID;

public final class CompanyContextHolder {
    private static final ThreadLocal<UUID> COMPANY_ID = new ThreadLocal<>();

    private CompanyContextHolder() {}

    public static void setCompanyId(UUID companyId) {
        COMPANY_ID.set(companyId);
    }

    public static UUID getCompanyId() {
        return COMPANY_ID.get();
    }

    public static UUID requireCompanyId() {
        UUID id = COMPANY_ID.get();
        if (id == null) {
            throw new IllegalStateException("Missing tenant context (X-Company-Id header is required)");
        }
        return id;
    }

    public static void clear() {
        COMPANY_ID.remove();
    }
}
