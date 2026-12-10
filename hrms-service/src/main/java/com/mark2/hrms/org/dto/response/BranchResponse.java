package com.mark2.hrms.org.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BranchResponse {
    private UUID id;
    private UUID companyId;
    private UUID organizationId;
    private UUID inventoryWarehouseId;
    private String code;
    private String name;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String country;
    private String postalCode;
    private String phone;
    private String email;
    private String timezone;
    private Double latitude;
    private Double longitude;
    private Integer geofenceRadiusMeters;
    private Boolean isHeadOffice;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
