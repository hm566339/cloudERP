package com.erp.workflow.dto.flow;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentFlowTransitionDto {
    @JsonAlias({"sourceDocumentType"})
    private String sourceDocType;

    @JsonAlias({"targetDocumentType"})
    private String targetDocType;

    private String actionName;

    @JsonAlias({"label"})
    private String buttonLabel;

    @Builder.Default
    private boolean isAllowed = true;
    @Builder.Default
    private boolean requiresApproval = false;
    @Builder.Default
    private boolean requiresCustomerAcceptance = false;
    @Builder.Default
    private boolean autoConvert = false;
    private String conversionEndpoint;
    private String requiredPermission;
    private List<String> requiredSourceStatuses;

    @JsonProperty("sourceDocumentType")
    public String getSourceDocumentType() {
        return sourceDocType;
    }

    @JsonProperty("targetDocumentType")
    public String getTargetDocumentType() {
        return targetDocType;
    }

    @JsonProperty("label")
    public String getLabel() {
        return buttonLabel != null && !buttonLabel.isBlank() ? buttonLabel : actionName;
    }
}
