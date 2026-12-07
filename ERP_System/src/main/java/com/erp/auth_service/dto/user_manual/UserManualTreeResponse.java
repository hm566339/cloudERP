package com.erp.auth_service.dto.user_manual;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserManualTreeResponse {
    @Builder.Default
    private List<UserManualFolderDto> folders = new ArrayList<>();
    private Integer totalFolders;
    private Integer totalFiles;
    private Boolean readOnly;
}
