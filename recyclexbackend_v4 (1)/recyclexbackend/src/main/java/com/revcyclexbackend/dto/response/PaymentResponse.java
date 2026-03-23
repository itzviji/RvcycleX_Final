package com.revcyclexbackend.dto.response;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class PaymentResponse {

    private Long paymentId;

    // Claim
    private Long claimId;
    private String claimNumber;
    private String claimStatus;

    // Patient
    private String patientName;
    private String patientPhone;
    private String patientEmail;

    // Insurance
    private String payerName;
    private String policyNumber;
    private BigDecimal coverageLimit;

    // Service
    private LocalDate serviceDate;

    // Billing breakdown
    private BigDecimal totalBilledAmount;    // original charge
    private BigDecimal approvedAmount;       // 80% of billed
    private BigDecimal insurancePayment;     // min(approved, coverage)
    private BigDecimal patientPayment;       // approved - insurance
    private BigDecimal adjustmentAmount;     // billed - approved (write-off)
    private String adjustmentReason;

    private String transactionReference;
    private LocalDate datePosted;
    private String postedBy;
    private LocalDateTime createdAt;
}
