package com.revcyclexbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VerifyDenialRequest {

    @NotBlank
    private String reasonCode;

    private String category;

    @NotBlank
    private String detailedReason;
}
