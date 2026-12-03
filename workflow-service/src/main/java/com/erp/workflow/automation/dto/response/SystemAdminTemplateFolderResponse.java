package com.erp.workflow.automation.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemAdminTemplateFolderResponse {

    private UUID id;
    private String name;
    private UUID parentFolderId;
    private String parentFolderName;
    private String fullPath;
    private Integer displayOrder;
    private boolean isSystemFolder;
    private int templateCount;
    private int childFolderCount;
    @Builder.Default
    private List<SystemAdminTemplateFolderResponse> children = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
