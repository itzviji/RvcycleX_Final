package com.revcyclexbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "denials")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Denial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long denialId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    // Auto-populated from patient at denial creation time
    private String patientName;
    private String patientPhone;
    private String patientEmail;

    private LocalDate denialDate;
    private String reasonCode;
    private String category;

    // Pipe-separated scrubber error messages (auto-filled on claim denial)
    @Column(columnDefinition = "TEXT")
    private String scrubReasons;

    // Analyst fills this in when verifying
    @Column(columnDefinition = "TEXT")
    private String detailedReason;

    // OPEN → DENIAL_VERIFIED
    private String status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private User verifiedBy;

    private LocalDateTime verifiedAt;

    private LocalDateTime createdAt = LocalDateTime.now();
}
