package com.revcyclexbackend.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.revcyclexbackend.dto.request.ClaimRequest;
import com.revcyclexbackend.dto.response.ApiResponse;
import com.revcyclexbackend.dto.response.ClaimResponse;
import com.revcyclexbackend.dto.response.EncounterResponse;
import com.revcyclexbackend.entity.ClaimStatusHistory;
import com.revcyclexbackend.repository.ClaimStatusHistoryRepository;
import com.revcyclexbackend.service.ClaimService;
import com.revcyclexbackend.service.EncounterService;
import com.revcyclexbackend.util.SecurityHelper;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/claims")
@PreAuthorize("hasAnyRole('ADMIN', 'BILLER')")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimService claimService;
    private final ClaimStatusHistoryRepository claimStatusHistoryRepository;
    private final EncounterService encounterService;
    private final SecurityHelper securityHelper;

    // 1. Get encounters that are charged and have no claim yet (biller selects from here)
    @GetMapping("/encounters-for-claim")
    public ResponseEntity<ApiResponse<List<EncounterResponse>>> getEncountersForClaim() {
        return ResponseEntity.ok(ApiResponse.success("Encounters available for claim creation",
                encounterService.getUnclaimedChargedEncounters()));
    }

    // 2. Create a claim (DRAFT)
    @PostMapping
    public ResponseEntity<ApiResponse<ClaimResponse>> createClaim(@Valid @RequestBody ClaimRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Claim created",
                claimService.createClaim(request, securityHelper.getCurrentUserId())));
    }

    // 3. Scrub and decide — validates all rules, instantly sets APPROVED or DENIED
    @PostMapping("/{claimId}/scrub")
    public ResponseEntity<ApiResponse<ClaimResponse>> scrubAndDecide(@PathVariable Long claimId) {
        ClaimResponse response = claimService.scrubAndDecide(claimId, securityHelper.getCurrentUserId());
        String message = "APPROVED".equals(response.getStatus())
                ? "Claim APPROVED"
                : "Claim DENIED: " + response.getDecisionReasons();
        return ResponseEntity.ok(ApiResponse.success(message, response));
    }

    // 4. Get all claims
    @GetMapping
    public ResponseEntity<ApiResponse<List<ClaimResponse>>> getAllClaims() {
        return ResponseEntity.ok(ApiResponse.success(claimService.getAllClaims()));
    }

    // 5. Get claim by ID
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ClaimResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(claimService.getById(id)));
    }

    // 6. Get claims by status (DRAFT / APPROVED / DENIED / PAID)
    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<List<ClaimResponse>>> getByStatus(@PathVariable String status) {
        return ResponseEntity.ok(ApiResponse.success(claimService.getByStatus(status)));
    }

    // 7. Get claim status history
    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<ClaimStatusHistory>>> getClaimHistory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                claimStatusHistoryRepository.findByClaim_ClaimIdOrderByChangedAtDesc(id)));
    }
}
