package com.mark2.hrms.org.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BranchRequest {
    private UUID organizationId;
    private UUID inventoryWarehouseId;

    private Boolean autoGenerateCode;

    @Size(max = 30)
    private String code;

    @NotBlank @Size(max = 150)
    private String name;

    @Size(max = 255) private String addressLine1;
    @Size(max = 255) private String addressLine2;
    @Size(max = 100) private String city;
    @Size(max = 100) private String state;
    @Size(max = 100) private String country;
    @Size(max = 20) private String postalCode;
    @Size(max = 30) private String phone;
    @Email @Size(max = 150) private String email;
    @Size(max = 64) private String timezone;
    private Double latitude;
    private Double longitude;
    private Integer geofenceRadiusMeters;
    private Boolean isHeadOffice;
    private Boolean isActive;
}
