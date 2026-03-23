package com.revcyclexbackend.dto.response;

import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class DenialResponse {
    private Long denialId;
    private Long claimId;
    private String claimNumber;

    // Patient details (auto-captured at denial time)
    private String patientName;
    private String patientPhone;
    private String patientEmail;

    private LocalDate denialDate;
    private String reasonCode;
    private String category;

    // Scrubber validation errors (auto-filled)
    private List<String> scrubReasons;

    // Analyst assessment (filled during verification)
    private String detailedReason;

    // OPEN or DENIAL_VERIFIED
    private String status;

    private String verifiedByName;
    private LocalDateTime verifiedAt;

    private LocalDateTime createdAt;
}
