package com.revcyclexbackend.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfWriter;
import com.revcyclexbackend.dto.request.VerifyDenialRequest;
import com.revcyclexbackend.dto.response.DenialResponse;
import com.revcyclexbackend.entity.Claim;
import com.revcyclexbackend.entity.Denial;
import com.revcyclexbackend.entity.Patient;
import com.revcyclexbackend.exception.BadRequestException;
import com.revcyclexbackend.exception.ResourceNotFoundException;
import com.revcyclexbackend.repository.DenialRepository;
import com.revcyclexbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DenialService {

    private final DenialRepository denialRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    /**
     * Auto-called by ClaimService when a claim is set to DENIED.
     * Saves denial record with scrubber error reasons and patient details.
     */
    @Transactional
    public void autoCreateFromScrub(Claim claim, List<String> scrubReasons) {
        // Guard: only create once per claim
        if (!denialRepository.findByClaim_ClaimId(claim.getClaimId()).isEmpty()) {
            return;
        }

        Patient patient = claim.getEncounter().getPatient();

        Denial denial = new Denial();
        denial.setClaim(claim);
        denial.setPatientName(patient.getName());
        denial.setPatientPhone(patient.getPhone());
        denial.setPatientEmail(patient.getEmail());
        denial.setDenialDate(LocalDate.now());
        denial.setReasonCode("SCRUB_FAILED");
        denial.setCategory("VALIDATION");
        denial.setScrubReasons(String.join("|", scrubReasons));
        denial.setStatus("OPEN");
        denial.setCreatedAt(LocalDateTime.now());

        denialRepository.save(denial);
    }

    /**
     * Returns all OPEN denials — shown to Denial Analyst on login.
     */
    @Transactional(readOnly = true)
    public List<DenialResponse> getOpenDenials() {
        return denialRepository.findByStatus("OPEN")
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DenialResponse> getAllDenials() {
        return denialRepository.findAll()
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DenialResponse> getDenialsByStatus(String status) {
        return denialRepository.findByStatus(status)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DenialResponse> getDenialsByClaim(Long claimId) {
        return denialRepository.findByClaim_ClaimId(claimId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    /**
     * Denial Analyst verifies a denial: fills in reasonCode, category,
     * detailedReason. Sets status to DENIAL_VERIFIED.
     */
    @Transactional
    public DenialResponse verifyDenial(Long denialId, VerifyDenialRequest request, Long analystId) {
        Denial denial = denialRepository.findById(denialId)
                .orElseThrow(() -> new ResourceNotFoundException("Denial not found: " + denialId));

        if (!"OPEN".equals(denial.getStatus())) {
            throw new BadRequestException("Only OPEN denials can be verified. Current status: " + denial.getStatus());
        }

        denial.setReasonCode(request.getReasonCode());
        denial.setCategory(request.getCategory());
        denial.setDetailedReason(request.getDetailedReason());
        denial.setStatus("DENIAL_VERIFIED");
        denial.setVerifiedAt(LocalDateTime.now());
        userRepository.findById(analystId).ifPresent(denial::setVerifiedBy);

        Denial saved = denialRepository.save(denial);
        auditLogService.log(analystId, "DENIAL", denialId, "STATUS_CHANGE", "OPEN", "DENIAL_VERIFIED");
        return toResponse(saved);
    }

    /**
     * Generates a structured PDF report for a DENIAL_VERIFIED denial.
     * Returns the PDF as a byte array for download.
     */
    @Transactional(readOnly = true)
    public byte[] generateReport(Long denialId) {
        Denial denial = denialRepository.findById(denialId)
                .orElseThrow(() -> new ResourceNotFoundException("Denial not found: " + denialId));

        if (!"DENIAL_VERIFIED".equals(denial.getStatus())) {
            throw new BadRequestException("Report can only be generated for DENIAL_VERIFIED denials");
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13);
            Font labelFont  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font valueFont  = FontFactory.getFont(FontFactory.HELVETICA, 11);
            Font errorFont  = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 10);

            // Title
            Paragraph title = new Paragraph("ReCycleX — Denial Report", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);
            document.add(new Paragraph("Generated: " + LocalDateTime.now(), valueFont));
            document.add(Chunk.NEWLINE);

            // ── Denial Details ──
            document.add(new Paragraph("Denial Details", sectionFont));
            document.add(line("Denial ID",     String.valueOf(denial.getDenialId()), labelFont, valueFont));
            document.add(line("Denial Date",   String.valueOf(denial.getDenialDate()), labelFont, valueFont));
            document.add(line("Status",        denial.getStatus(), labelFont, valueFont));
            document.add(Chunk.NEWLINE);

            // ── Claim Details ──
            document.add(new Paragraph("Claim Details", sectionFont));
            document.add(line("Claim Number",      denial.getClaim().getClaimNumber(), labelFont, valueFont));
            document.add(line("Total Billed",      "$" + denial.getClaim().getTotalBilledAmount(), labelFont, valueFont));
            document.add(line("Payer",             denial.getClaim().getPayer().getPayerName(), labelFont, valueFont));
            document.add(Chunk.NEWLINE);

            // ── Patient Details ──
            document.add(new Paragraph("Patient Details", sectionFont));
            document.add(line("Patient Name",  denial.getPatientName(),  labelFont, valueFont));
            document.add(line("Phone",         denial.getPatientPhone(), labelFont, valueFont));
            document.add(line("Email",         denial.getPatientEmail() != null ? denial.getPatientEmail() : "N/A", labelFont, valueFont));
            document.add(Chunk.NEWLINE);

            // ── Denial Reasons ──
            document.add(new Paragraph("Denial Reasons", sectionFont));
            document.add(line("Reason Code",   denial.getReasonCode(), labelFont, valueFont));
            document.add(line("Category",      denial.getCategory() != null ? denial.getCategory() : "N/A", labelFont, valueFont));
            document.add(new Paragraph("System Validation Errors:", labelFont));
            if (denial.getScrubReasons() != null) {
                for (String reason : denial.getScrubReasons().split("\\|")) {
                    document.add(new Paragraph("  \u2022 " + reason.trim(), errorFont));
                }
            }
            document.add(Chunk.NEWLINE);

            // ── Analyst Assessment ──
            document.add(new Paragraph("Analyst Assessment", sectionFont));
            document.add(line("Detailed Reason", denial.getDetailedReason(), labelFont, valueFont));
            document.add(line("Verified By",
                    denial.getVerifiedBy() != null ? denial.getVerifiedBy().getName() : "N/A",
                    labelFont, valueFont));
            document.add(line("Verified At",
                    denial.getVerifiedAt() != null ? String.valueOf(denial.getVerifiedAt()) : "N/A",
                    labelFont, valueFont));

            document.close();
            return out.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate PDF report: " + e.getMessage(), e);
        }
    }

    /** Helper: builds a "Label: value" paragraph. */
    private Paragraph line(String label, String value, Font labelFont, Font valueFont) {
        Paragraph p = new Paragraph();
        p.add(new Chunk(label + ": ", labelFont));
        p.add(new Chunk(value != null ? value : "N/A", valueFont));
        return p;
    }

    public DenialResponse toResponse(Denial d) {
        DenialResponse r = new DenialResponse();
        r.setDenialId(d.getDenialId());
        r.setClaimId(d.getClaim().getClaimId());
        r.setClaimNumber(d.getClaim().getClaimNumber());
        r.setPatientName(d.getPatientName());
        r.setPatientPhone(d.getPatientPhone());
        r.setPatientEmail(d.getPatientEmail());
        r.setDenialDate(d.getDenialDate());
        r.setReasonCode(d.getReasonCode());
        r.setCategory(d.getCategory());
        if (d.getScrubReasons() != null && !d.getScrubReasons().isBlank()) {
            r.setScrubReasons(List.of(d.getScrubReasons().split("\\|")));
        } else {
            r.setScrubReasons(List.of());
        }
        r.setDetailedReason(d.getDetailedReason());
        r.setStatus(d.getStatus());
        r.setVerifiedByName(d.getVerifiedBy() != null ? d.getVerifiedBy().getName() : null);
        r.setVerifiedAt(d.getVerifiedAt());
        r.setCreatedAt(d.getCreatedAt());
        return r;
    }
}
