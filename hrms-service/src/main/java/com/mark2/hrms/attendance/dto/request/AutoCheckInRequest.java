package com.mark2.hrms.attendance.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutoCheckInRequest {
    private Double latitude;
    private Double longitude;
    private Double accuracyMeters;
}
