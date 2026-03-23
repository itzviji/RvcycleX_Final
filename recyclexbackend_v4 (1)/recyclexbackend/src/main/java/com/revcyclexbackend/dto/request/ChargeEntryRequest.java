package com.revcyclexbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ChargeEntryRequest {
    @NotNull
    private Long encounterId;

    @NotBlank
    private String icdCode;

    @NotBlank
    private String cptCode;

    @NotNull
    private Integer units;
}
