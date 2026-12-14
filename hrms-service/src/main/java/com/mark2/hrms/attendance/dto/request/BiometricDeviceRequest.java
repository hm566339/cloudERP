package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.BiometricConnectionMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BiometricDeviceRequest {
    private UUID branchId;
    private Boolean autoGenerateCode;
    @Size(max = 60) private String deviceCode;
    @NotBlank @Size(max = 150) private String deviceName;
    @Size(max = 80) private String manufacturer;
    @Size(max = 80) private String model;
    @Size(max = 100) private String serialNumber;
    private BiometricConnectionMode connectionMode;
    @Size(max = 64) private String ipAddress;
    @Min(1) @Max(65535) private Integer port;
    private String apiEndpoint;
    private String apiKey;
    private Boolean isActive;
}
