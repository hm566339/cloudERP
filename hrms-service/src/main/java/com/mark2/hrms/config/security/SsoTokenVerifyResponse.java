package com.mark2.hrms.config.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class SsoTokenVerifyResponse {
    private boolean valid;
    private SsoUser user;
    private SsoOrganization organization;
    private SsoCompany currentCompany;
    private List<SsoFeature> features;
    private List<SsoPermission> permissions;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoUser {
        private UUID id;
        private String username;
        private String fullName;
        private String empId;
        private String companyCode;
        private UUID companyId;
        private UUID organizationId;
        private String organizationCode;
        private String accessMode;
        private String accountStatus;
        private List<SsoRole> role;
        private List<SsoFeature> features;
        private List<SsoPermission> permissions;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoOrganization {
        private UUID id;
        private String code;
        private String name;
        private String status;
        private String accessMode;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoCompany {
        private UUID id;
        private String code;
        private String name;
        private String legalName;
        private Boolean active;
        private SsoMembership membership;
        private List<SsoModule> modules;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoMembership {
        private String status;
        private SsoRole role;
        private List<SsoRole> roles;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoModule {
        private UUID id;
        private String name;
        private String code;
        private Boolean active;
        private List<SsoFeature> features;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoRole {
        private String name;
        @Builder.Default
        private boolean status = true;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoFeature {
        private String code;
        private String featureCode;
        private String name;
        private List<SsoPermission> permissions;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoPermission {
        private String moduleName;
        private String featureCode;
        private String action;
        private String permissionCode;
        private Boolean active;
        private Boolean allowed;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Wrapper {
        private boolean success;
        private String message;
        private SsoTokenVerifyResponse data;
    }
}
