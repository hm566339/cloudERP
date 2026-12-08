package com.mark2.hrms.config.security;

import com.mark2.hrms.common.tenant.CompanyContextHolder;

import java.util.UUID;

public final class CurrentUserContext {

    private static final ThreadLocal<UUID> USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> USERNAME = new ThreadLocal<>();
    private static final ThreadLocal<String> USER_FULL_NAME = new ThreadLocal<>();
    private static final ThreadLocal<String> USER_ROLE = new ThreadLocal<>();
    private static final ThreadLocal<UUID> ORGANIZATION_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> ORGANIZATION_CODE = new ThreadLocal<>();
    private static final ThreadLocal<String> ACCESS_MODE = new ThreadLocal<>();

    private CurrentUserContext() {}

    public static void setCompanyId(UUID companyId) { CompanyContextHolder.setCompanyId(companyId); }
    public static UUID getCompanyId() { return CompanyContextHolder.getCompanyId(); }
    public static void clearCompanyId() { CompanyContextHolder.clear(); }

    public static void setUserId(UUID userId) { USER_ID.set(userId); }
    public static UUID getUserId() { return USER_ID.get(); }

    public static void setUsername(String username) { USERNAME.set(username); }
    public static String getUsername() { return USERNAME.get(); }

    public static void setUserFullName(String fullName) { USER_FULL_NAME.set(fullName); }
    public static String getUserFullName() { return USER_FULL_NAME.get(); }

    public static void setUserRole(String role) { USER_ROLE.set(role); }
    public static String getUserRole() { return USER_ROLE.get(); }

    public static void setOrganizationId(UUID organizationId) { ORGANIZATION_ID.set(organizationId); }
    public static UUID getOrganizationId() { return ORGANIZATION_ID.get(); }

    public static void setOrganizationCode(String organizationCode) { ORGANIZATION_CODE.set(organizationCode); }
    public static String getOrganizationCode() { return ORGANIZATION_CODE.get(); }

    public static void setAccessMode(String accessMode) { ACCESS_MODE.set(accessMode); }
    public static String getAccessMode() { return ACCESS_MODE.get(); }

    public static void clear() {
        CompanyContextHolder.clear();
        USER_ID.remove();
        USERNAME.remove();
        USER_FULL_NAME.remove();
        USER_ROLE.remove();
        ORGANIZATION_ID.remove();
        ORGANIZATION_CODE.remove();
        ACCESS_MODE.remove();
    }
}
