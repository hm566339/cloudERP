package com.mark2.hrms.attendance.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class BiometricWebhookPushResponse {
    private UUID deviceId;
    private String deviceCode;
    private int receivedCount;
    private int processedCount;
    private int duplicateCount;
    private int failedCount;
    private List<String> errors;
}
