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
    public static class SsoRole {
        private String name;
        private boolean status;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SsoFeature {
        private String featureCode;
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
