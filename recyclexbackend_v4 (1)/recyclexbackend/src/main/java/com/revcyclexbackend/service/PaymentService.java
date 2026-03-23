package com.revcyclexbackend.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.revcyclexbackend.dto.request.PaymentRequest;
import com.revcyclexbackend.dto.response.ClaimResponse;
import com.revcyclexbackend.dto.response.PaymentResponse;
import com.revcyclexbackend.entity.*;
import com.revcyclexbackend.exception.BadRequestException;
import com.revcyclexbackend.exception.ResourceNotFoundException;
import com.revcyclexbackend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ClaimRepository claimRepository;
    private final InsuranceRepository insuranceRepository;
    private final UserRepository userRepository;
    private final ClaimService claimService;
    private final AuditLogService auditLogService;

    /**
     * Returns all APPROVED claims — shown to Payment Poster on login.
     */
    @Transactional(readOnly = true)
    public List<ClaimResponse> getApprovedClaims() {
        return claimRepository.findByStatusAndIsDeletedFalse("APPROVED")
                .stream().map(claimService::toResponse).collect(Collectors.toList());
    }

    /**
     * Processes payment for an APPROVED claim.
     * Auto-calculates all amounts from claim + insurance coverage.
     *
     * Calculation:
     *   adjustmentAmount  = totalBilledAmount - approvedAmount   (contractual write-off, 20%)
     *   insurancePayment  = min(approvedAmount, coverageLimit)   (insurance pays up to their limit)
     *   patientPayment    = max(0, approvedAmount - insurancePayment)  (patient pays the rest)
     *
     * Sets claim status to PAYMENT_PROCESSED.
     */
    @Transactional
    public PaymentResponse processPayment(PaymentRequest request, Long posterId) {
        Claim claim = claimRepository.findByClaimIdAndIsDeletedFalse(request.getClaimId())
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));

        if (!"APPROVED".equals(claim.getStatus())) {
            throw new BadRequestException("Payment can only be processed for APPROVED claims. Current status: " + claim.getStatus());
        }

        // Fetch patient's insurance to get coverage limit
        Long patientId = claim.getEncounter().getPatient().getPatientId();
        Insurance insurance = insuranceRepository
                .findFirstByPatient_PatientIdAndIsDeletedFalse(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("No active insurance found for patient"));

        BigDecimal totalBilled    = claim.getTotalBilledAmount() != null ? claim.getTotalBilledAmount() : BigDecimal.ZERO;
        BigDecimal approved       = claim.getApprovedAmount()    != null ? claim.getApprovedAmount()    : BigDecimal.ZERO;
        BigDecimal coverageLimit  = insurance.getCoverageLimit() != null ? insurance.getCoverageLimit() : BigDecimal.ZERO;

        // Auto-calculate all amounts
        BigDecimal adjustmentAmount = totalBilled.subtract(approved);                          // write-off (20%)
        BigDecimal insurancePayment = approved.min(coverageLimit);                             // insurance cap
        BigDecimal patientPayment   = approved.subtract(insurancePayment).max(BigDecimal.ZERO); // patient pays rest

        User poster = userRepository.findById(posterId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Payment payment = new Payment();
        payment.setClaim(claim);
        payment.setTransactionReference(request.getTransactionReference());
        payment.setTotalBilledAmount(totalBilled);
        payment.setApprovedAmount(approved);
        payment.setCoverageLimit(coverageLimit);
        payment.setInsurancePayment(insurancePayment);
        payment.setPatientPayment(patientPayment);
        payment.setAdjustmentAmount(adjustmentAmount);
        payment.setAdjustmentReason(request.getAdjustmentReason());
        payment.setDatePosted(request.getDatePosted());
        payment.setCreatedBy(poster);
        payment.setCreatedAt(LocalDateTime.now());

        Payment saved = paymentRepository.save(payment);

        // Update claim status to PAYMENT_PROCESSED
        claim.setStatus("PAYMENT_PROCESSED");
        claimRepository.save(claim);

        auditLogService.log(posterId, "PAYMENT", saved.getPaymentId(), "CREATE",
                null, "Claim: " + claim.getClaimNumber());

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsByClaim(Long claimId) {
        return paymentRepository.findByClaim_ClaimId(claimId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long paymentId) {
        Payment p = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        return toResponse(p);
    }

    /**
     * Generates a structured PDF payment invoice for download.
     */
    @Transactional(readOnly = true)
    public byte[] generateInvoice(Long paymentId) {
        Payment p = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
            Font labelFont   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
            Font valueFont   = FontFactory.getFont(FontFactory.HELVETICA, 10);
            Font smallFont   = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9);

            // ── Header ──
            Paragraph title = new Paragraph("ReCycleX \u2014 Payment Invoice", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            doc.add(title);
            doc.add(Chunk.NEWLINE);

            Paragraph invoiceNo = new Paragraph("Invoice No: PAY-" + p.getPaymentId()
                    + "     Date: " + p.getDatePosted(), valueFont);
            invoiceNo.setAlignment(Element.ALIGN_RIGHT);
            doc.add(invoiceNo);
            doc.add(Chunk.NEWLINE);

            // ── Patient Info ──
            Patient patient = p.getClaim().getEncounter().getPatient();
            doc.add(new Paragraph("Patient Information", sectionFont));
            doc.add(line("Name",  patient.getName(),  labelFont, valueFont));
            doc.add(line("Phone", patient.getPhone(), labelFont, valueFont));
            doc.add(line("Email", patient.getEmail() != null ? patient.getEmail() : "N/A", labelFont, valueFont));
            doc.add(Chunk.NEWLINE);

            // ── Claim & Insurance ──
            doc.add(new Paragraph("Claim & Insurance Details", sectionFont));
            doc.add(line("Claim Number",   p.getClaim().getClaimNumber(), labelFont, valueFont));
            doc.add(line("Service Date",   String.valueOf(p.getClaim().getEncounter().getServiceDate()), labelFont, valueFont));
            doc.add(line("Payer",          p.getClaim().getPayer().getPayerName(), labelFont, valueFont));
            doc.add(line("Coverage Limit", "$" + fmt(p.getCoverageLimit()), labelFont, valueFont));
            doc.add(Chunk.NEWLINE);

            // ── Billing Breakdown Table ──
            doc.add(new Paragraph("Billing Breakdown", sectionFont));
            doc.add(Chunk.NEWLINE);

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(80);
            table.setHorizontalAlignment(Element.ALIGN_LEFT);
            table.setWidths(new float[]{3f, 1.5f});

            addTableRow(table, "Total Billed Amount",           "$" + fmt(p.getTotalBilledAmount()), labelFont, valueFont, false);
            addTableRow(table, "Contractual Adjustment (20%)",  "- $" + fmt(p.getAdjustmentAmount()), labelFont, valueFont, false);
            addTableRow(table, "Approved Amount",               "$" + fmt(p.getApprovedAmount()), labelFont, valueFont, true);
            addTableRow(table, "Insurance Payment",             "- $" + fmt(p.getInsurancePayment()), labelFont, valueFont, false);
            addTableRow(table, "Patient Responsibility",        "$" + fmt(p.getPatientPayment()), labelFont, valueFont, true);
            doc.add(table);
            doc.add(Chunk.NEWLINE);

            doc.add(line("Adjustment Reason",   p.getAdjustmentReason(), labelFont, valueFont));
            doc.add(line("Transaction Ref",     p.getTransactionReference() != null ? p.getTransactionReference() : "N/A", labelFont, valueFont));
            doc.add(Chunk.NEWLINE);

            // ── Footer ──
            doc.add(new Paragraph("Payment Status: PAYMENT PROCESSED", sectionFont));
            doc.add(line("Posted By",   p.getCreatedBy() != null ? p.getCreatedBy().getName() : "N/A", labelFont, valueFont));
            doc.add(line("Posted On",   String.valueOf(p.getDatePosted()), labelFont, valueFont));
            doc.add(Chunk.NEWLINE);
            doc.add(new Paragraph("This is a system-generated invoice.", smallFont));

            doc.close();
            return out.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate payment invoice: " + e.getMessage(), e);
        }
    }

    // ── Helpers ──

    private String fmt(BigDecimal value) {
        return value != null ? String.format("%.2f", value) : "0.00";
    }

    private Paragraph line(String label, String value, Font labelFont, Font valueFont) {
        Paragraph p = new Paragraph();
        p.add(new Chunk(label + ": ", labelFont));
        p.add(new Chunk(value != null ? value : "N/A", valueFont));
        return p;
    }

    private void addTableRow(PdfPTable table, String label, String value,
                              Font labelFont, Font valueFont, boolean highlight) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        labelCell.setBorder(Rectangle.BOTTOM);
        valueCell.setBorder(Rectangle.BOTTOM);
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (highlight) {
            labelCell.setBackgroundColor(new Color(220, 230, 241));
            valueCell.setBackgroundColor(new Color(220, 230, 241));
        }
        table.addCell(labelCell);
        table.addCell(valueCell);
    }

    public PaymentResponse toResponse(Payment p) {
        PaymentResponse r = new PaymentResponse();
        r.setPaymentId(p.getPaymentId());
        r.setClaimId(p.getClaim().getClaimId());
        r.setClaimNumber(p.getClaim().getClaimNumber());
        r.setClaimStatus(p.getClaim().getStatus());

        Patient patient = p.getClaim().getEncounter().getPatient();
        r.setPatientName(patient.getName());
        r.setPatientPhone(patient.getPhone());
        r.setPatientEmail(patient.getEmail());

        r.setPayerName(p.getClaim().getPayer().getPayerName());
        r.setServiceDate(p.getClaim().getEncounter().getServiceDate());
        r.setCoverageLimit(p.getCoverageLimit());

        r.setTotalBilledAmount(p.getTotalBilledAmount());
        r.setApprovedAmount(p.getApprovedAmount());
        r.setInsurancePayment(p.getInsurancePayment());
        r.setPatientPayment(p.getPatientPayment());
        r.setAdjustmentAmount(p.getAdjustmentAmount());
        r.setAdjustmentReason(p.getAdjustmentReason());

        r.setTransactionReference(p.getTransactionReference());
        r.setDatePosted(p.getDatePosted());
        r.setPostedBy(p.getCreatedBy() != null ? p.getCreatedBy().getName() : null);
        r.setCreatedAt(p.getCreatedAt());
        return r;
    }
}
