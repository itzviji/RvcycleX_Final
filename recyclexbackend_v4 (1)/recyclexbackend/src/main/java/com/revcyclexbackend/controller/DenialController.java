package com.revcyclexbackend.controller;

import com.revcyclexbackend.dto.request.VerifyDenialRequest;
import com.revcyclexbackend.dto.response.ApiResponse;
import com.revcyclexbackend.dto.response.DenialResponse;
import com.revcyclexbackend.service.DenialService;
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
@RequestMapping("/api/denials")
@PreAuthorize("hasAnyRole('ADMIN', 'DENIAL_ANALYST')")
@RequiredArgsConstructor
public class DenialController {

    private final DenialService denialService;
    private final SecurityHelper securityHelper;

    // 1. All OPEN denials — shown to Denial Analyst on login
    @GetMapping("/open")
    public ResponseEntity<ApiResponse<List<DenialResponse>>> getOpenDenials() {
        return ResponseEntity.ok(ApiResponse.success(
                "Open denials awaiting review", denialService.getOpenDenials()));
    }

    // 2. All denials (any status)
    @GetMapping
    public ResponseEntity<ApiResponse<List<DenialResponse>>> getAll() {
        return ResponseEntity.ok(ApiResponse.success(denialService.getAllDenials()));
    }

    // 3. Filter by status: OPEN or DENIAL_VERIFIED
    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<List<DenialResponse>>> getByStatus(@PathVariable String status) {
        return ResponseEntity.ok(ApiResponse.success(denialService.getDenialsByStatus(status)));
    }

    // 4. Denials for a specific claim
    @GetMapping("/claim/{claimId}")
    public ResponseEntity<ApiResponse<List<DenialResponse>>> getByClaim(@PathVariable Long claimId) {
        return ResponseEntity.ok(ApiResponse.success(denialService.getDenialsByClaim(claimId)));
    }

    // 5. Analyst verifies a denial — fills in reasonCode, category, detailedReason
    //    Sets status to DENIAL_VERIFIED
    @PatchMapping("/{id}/verify")
    public ResponseEntity<ApiResponse<DenialResponse>> verifyDenial(
            @PathVariable Long id,
            @Valid @RequestBody VerifyDenialRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Denial verified",
                denialService.verifyDenial(id, request, securityHelper.getCurrentUserId())));
    }

    // 6. Generate PDF report for a DENIAL_VERIFIED denial — downloadable
    @GetMapping("/{id}/report")
    public ResponseEntity<byte[]> generateReport(@PathVariable Long id) {
        byte[] pdf = denialService.generateReport(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"denial-report-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
