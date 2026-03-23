package com.revcyclexbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    private String transactionReference;

    // Auto-calculated from claim + insurance coverage
    private BigDecimal totalBilledAmount;   // original billed
    private BigDecimal approvedAmount;      // 80% of billed (set by scrubber)
    private BigDecimal coverageLimit;       // from patient's insurance
    private BigDecimal insurancePayment;    // min(approvedAmount, coverageLimit)
    private BigDecimal patientPayment;      // approvedAmount - insurancePayment
    private BigDecimal adjustmentAmount;    // totalBilled - approvedAmount (write-off)

    private String adjustmentReason;        // poster enters reason

    private LocalDate datePosted;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    private LocalDateTime createdAt = LocalDateTime.now();
}
