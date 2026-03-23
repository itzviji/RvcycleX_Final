package com.revcyclexbackend.dto.response;

import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class EncounterResponse {
    private Long encounterId;
    private Long patientId;
    private String patientName;
    private Long doctorId;
    private String doctorName;
    private LocalDate serviceDate;
    private String diagnosisNotes;
    private Boolean charged;
    private LocalDateTime createdAt;
}
