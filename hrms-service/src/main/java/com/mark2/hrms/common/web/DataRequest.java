package com.mark2.hrms.common.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DataRequest<T> {
    @NotNull(message = "data payload is required")
    @Valid
    private T data;
}
