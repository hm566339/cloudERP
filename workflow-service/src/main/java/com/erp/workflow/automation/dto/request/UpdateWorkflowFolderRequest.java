package com.erp.workflow.automation.dto.request;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateWorkflowFolderRequest {

    @Size(max = 100, message = "Folder name must not exceed 100 characters")
    private String folderName;
}
