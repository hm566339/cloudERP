package com.mark2.hrms.org.dto.request;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DesignationRequest {
    private static final Map<String, Integer> GRADE_LABEL_MAP = Map.ofEntries(
            Map.entry("ENTRY", 1),
            Map.entry("JUNIOR", 1),
            Map.entry("L1", 1),
            Map.entry("MID", 2),
            Map.entry("INTERMEDIATE", 2),
            Map.entry("L2", 2),
            Map.entry("SENIOR", 3),
            Map.entry("L3", 3),
            Map.entry("LEAD", 4),
            Map.entry("PRINCIPAL", 4),
            Map.entry("L4", 4),
            Map.entry("MANAGER", 5),
            Map.entry("DIRECTOR", 5),
            Map.entry("L5", 5)
    );

    private UUID departmentId;

    private Boolean autoGenerateCode;

    @Size(max = 30)
    private String code;

    @NotBlank @Size(max = 150)
    private String title;

    @Min(1)
    private Integer gradeLevel;

    private String description;
    private Boolean isActive;

    @JsonSetter("gradeLevel")
    public void setGradeLevel(Object raw) {
        if (raw == null) {
            this.gradeLevel = null;
            return;
        }
        if (raw instanceof Number num) {
            this.gradeLevel = num.intValue();
            return;
        }
        String text = raw.toString().trim();
        if (text.isEmpty()) {
            this.gradeLevel = null;
            return;
        }
        if (text.matches("^-?\\d+$")) {
            this.gradeLevel = Integer.parseInt(text);
            return;
        }
        Integer mapped = GRADE_LABEL_MAP.get(text.toUpperCase(Locale.ROOT));
        if (mapped != null) {
            this.gradeLevel = mapped;
            return;
        }
        throw new IllegalArgumentException("Grade level must be a positive integer (e.g. 1, 2, 3), got: " + text);
    }
}
