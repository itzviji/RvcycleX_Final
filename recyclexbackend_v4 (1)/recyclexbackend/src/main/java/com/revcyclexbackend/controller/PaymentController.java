package com.revcyclexbackend.controller;

import com.revcyclexbackend.dto.request.PaymentRequest;
import com.revcyclexbackend.dto.response.ApiResponse;
import com.revcyclexbackend.dto.response.ClaimResponse;
import com.revcyclexbackend.dto.response.PaymentResponse;
import com.revcyclexbackend.service.PaymentService;
import com.revcyclexbackend.util.SecurityHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@PreAuthorize("hasAnyRole('ADMIN', 'PAYMENT_POSTER')")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final SecurityHelper securityHelper;

    // 1. Approved claims — Payment Poster's landing page
    @GetMapping("/approved-claims")
    public ResponseEntity<ApiResponse<List<ClaimResponse>>> getApprovedClaims() {
        return ResponseEntity.ok(ApiResponse.success(
                "Approved claims ready for payment processing",
                paymentService.getApprovedClaims()));
    }

    // 2. Process payment — auto-calculates all amounts from claim + insurance
    @PostMapping
    public ResponseEntity<ApiResponse<PaymentResponse>> processPayment(
            @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Payment processed successfully",
                paymentService.processPayment(request, securityHelper.getCurrentUserId())));
    }

    // 3. Get all payments for a specific claim
    @GetMapping("/claim/{claimId}")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getByClaim(@PathVariable Long claimId) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getPaymentsByClaim(claimId)));
    }

    // 4. Get payment by ID
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PaymentResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getPaymentById(id)));
    }

    // 5. Generate PDF payment invoice — downloadable
    @GetMapping("/{id}/invoice")
    public ResponseEntity<byte[]> generateInvoice(@PathVariable Long id) {
        byte[] pdf = paymentService.generateInvoice(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"payment-invoice-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
