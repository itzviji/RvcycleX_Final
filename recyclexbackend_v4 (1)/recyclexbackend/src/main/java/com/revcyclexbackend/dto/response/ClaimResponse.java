package com.revcyclexbackend.dto.response;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ClaimResponse {
    private Long claimId;
    private Long encounterId;
    private Long patientId;
    private String patientName;
    private Long payerId;
    private String payerName;
    private String claimNumber;
    private String status;
    private BigDecimal totalBilledAmount;
    private BigDecimal approvedAmount;
    private List<String> decisionReasons;
    private LocalDateTime createdAt;
}
