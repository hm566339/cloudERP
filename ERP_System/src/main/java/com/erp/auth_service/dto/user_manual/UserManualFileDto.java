package com.erp.auth_service.dto.user_manual;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserManualFileDto {
    private UUID id;
    private UUID folderId;
    private UUID companyId;
    private UUID sourceFileId;
    private String title;
    private String slug;
    private String summary;
    private String contentMarkdown;
    private String modulePath;
    private Integer sortOrder;
    private String status;
    private Integer version;
    private String updatedByUsername;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
