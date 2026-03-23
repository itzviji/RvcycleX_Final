package com.revcyclexbackend.controller;

import com.revcyclexbackend.dto.request.ChargeEntryRequest;
import com.revcyclexbackend.dto.response.ApiResponse;
import com.revcyclexbackend.dto.response.ChargeEntryResponse;
import com.revcyclexbackend.entity.CptMaster;
import com.revcyclexbackend.entity.IcdMaster;
import com.revcyclexbackend.repository.CptMasterRepository;
import com.revcyclexbackend.repository.IcdMasterRepository;
import com.revcyclexbackend.service.ChargeEntryService;
import com.revcyclexbackend.util.SecurityHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/charges")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICAL_CODER')")
@RequiredArgsConstructor
public class ChargeEntryController {

    private final ChargeEntryService chargeEntryService;
    private final IcdMasterRepository icdMasterRepository;
    private final CptMasterRepository cptMasterRepository;
    private final SecurityHelper securityHelper;

    @PostMapping
    public ResponseEntity<ApiResponse<ChargeEntryResponse>> addCharge(
            @Valid @RequestBody ChargeEntryRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Charge added",
                chargeEntryService.addCharge(request, securityHelper.getCurrentUserId())));
    }

    @GetMapping("/encounter/{encounterId}")
    public ResponseEntity<ApiResponse<List<ChargeEntryResponse>>> getByEncounter(
            @PathVariable Long encounterId) {
        return ResponseEntity.ok(ApiResponse.success(chargeEntryService.getChargesByEncounter(encounterId)));
    }

    @DeleteMapping("/{chargeId}")
    public ResponseEntity<ApiResponse<Void>> deleteCharge(@PathVariable Long chargeId) {
        chargeEntryService.deleteCharge(chargeId, securityHelper.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.success("Charge deleted", null));
    }

    @GetMapping("/icd")
    public ResponseEntity<ApiResponse<List<IcdMaster>>> searchIcd(
            @RequestParam(required = false) String keyword) {
        List<IcdMaster> result = keyword != null
                ? icdMasterRepository.findByDescriptionContainingIgnoreCase(keyword)
                : icdMasterRepository.findByIsActiveTrue();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/cpt")
    public ResponseEntity<ApiResponse<List<CptMaster>>> searchCpt(
            @RequestParam(required = false) String keyword) {
        List<CptMaster> result = keyword != null
                ? cptMasterRepository.findByDescriptionContainingIgnoreCase(keyword)
                : cptMasterRepository.findByIsActiveTrue();
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
