package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.PunchType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Data
public class BiometricWebhookPushRequest {

    private UUID deviceId;
    private String deviceCode;
    private UUID companyId;
    private String offlineBatchId;

    @Valid
    private List<PunchItem> punches;

    // Single-punch convenience fields when `punches` list is omitted
    private String biometricUserId;
    private OffsetDateTime punchTime;
    private PunchType punchType;
    private String idempotencyKey;

    @Data
    public static class PunchItem {
        @NotBlank
        private String biometricUserId;
        @NotNull
        private OffsetDateTime punchTime;
        private PunchType punchType = PunchType.AUTO;
        private String idempotencyKey;
    }
}
