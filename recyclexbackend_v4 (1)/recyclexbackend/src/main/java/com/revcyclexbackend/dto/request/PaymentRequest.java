package com.revcyclexbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDate;

@Data
public class PaymentRequest {

    @NotNull
    private Long claimId;

    private String transactionReference;

    // Reason for the contractual write-off (adjustmentAmount is auto-calculated)
    @NotBlank
    private String adjustmentReason;

    @NotNull
    private LocalDate datePosted;
}
