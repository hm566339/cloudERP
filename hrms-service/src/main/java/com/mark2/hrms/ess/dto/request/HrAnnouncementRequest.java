package com.mark2.hrms.ess.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrAnnouncementRequest {
    private UUID branchId;
    private UUID departmentId;
    @NotBlank @Size(max = 200) private String title;
    @NotBlank private String content;
    @Size(max = 20) private String priority;
    private OffsetDateTime publishedAt;
    private OffsetDateTime expiresAt;
    private Boolean isActive;
}
