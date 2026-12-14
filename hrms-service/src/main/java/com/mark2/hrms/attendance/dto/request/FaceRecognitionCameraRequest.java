package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.DeviceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FaceRecognitionCameraRequest {
    @NotNull private UUID branchId;
    private Boolean autoGenerateCode;
    @Size(max = 60) private String cameraCode;
    @NotBlank @Size(max = 150) private String cameraName;
    @Size(max = 150) private String locationLabel;
    @Size(max = 40) private String cameraType;
    private String deviceSecret;
    private DeviceStatus status;
    private Boolean isActive;
}
