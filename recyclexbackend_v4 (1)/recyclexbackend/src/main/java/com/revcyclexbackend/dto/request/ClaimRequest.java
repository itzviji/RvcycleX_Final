package com.revcyclexbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ClaimRequest {
    @NotNull
    private Long encounterId;

    @NotNull
    private Long payerId;
}