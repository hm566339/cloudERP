package com.erp.auth_service.dto.user_manual;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserManualFolderDto {
    private UUID id;
    private UUID parentId;
    private UUID companyId;
    private UUID sourceFolderId;
    private String moduleKey;
    private String name;
    private String slug;
    private String description;
    private Integer sortOrder;
    private Boolean isSystemDefault;
    private Boolean isPublished;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Builder.Default
    private List<UserManualFolderDto> children = new ArrayList<>();
    @Builder.Default
    private List<UserManualFileDto> files = new ArrayList<>();
}
