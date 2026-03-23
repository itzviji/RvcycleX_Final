package com.revcyclexbackend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revcyclexbackend.dto.request.ClaimRequest;
import com.revcyclexbackend.dto.response.ClaimResponse;
import com.revcyclexbackend.entity.Claim;
import com.revcyclexbackend.entity.ClaimStatusHistory;
import com.revcyclexbackend.entity.Encounter;
import com.revcyclexbackend.entity.Payer;
import com.revcyclexbackend.exception.BadRequestException;
import com.revcyclexbackend.exception.ResourceNotFoundException;
import com.revcyclexbackend.repository.ChargeEntryRepository;
import com.revcyclexbackend.repository.ClaimRepository;
import com.revcyclexbackend.repository.ClaimStatusHistoryRepository;
import com.revcyclexbackend.repository.EncounterRepository;
import com.revcyclexbackend.repository.PayerRepository;
import com.revcyclexbackend.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ClaimService {

    private final ClaimRepository claimRepository;
    private final EncounterRepository encounterRepository;
    private final PayerRepository payerRepository;
    private final UserRepository userRepository;
    private final ChargeEntryRepository chargeEntryRepository;
    private final ClaimStatusHistoryRepository claimStatusHistoryRepository;
    private final ClaimScrubberService scrubberService;
    private final DenialService denialService;
    private final AuditLogService auditLogService;
    private final ModelMapper modelMapper;

    /**
     * Creates a DRAFT claim for the given encounter.
     * Throws 400 if a claim already exists for that encounter.
     */
    @Transactional
    public ClaimResponse createClaim(ClaimRequest request, Long billerId) {
        Encounter encounter = encounterRepository.findByEncounterIdAndIsDeletedFalse(request.getEncounterId())
                .orElseThrow(() -> new ResourceNotFoundException("Encounter not found"));

        if (!claimRepository.findByEncounter_EncounterIdAndIsDeletedFalse(encounter.getEncounterId()).isEmpty()) {
            throw new BadRequestException("A claim already exists for this encounter");
        }

        Payer payer = payerRepository.findById(request.getPayerId())
                .orElseThrow(() -> new ResourceNotFoundException("Payer not found"));

        BigDecimal totalBilled = chargeEntryRepository.sumChargeAmountByEncounterId(request.getEncounterId());
        if (totalBilled == null) totalBilled = BigDecimal.ZERO;

        Claim claim = new Claim();
        claim.setEncounter(encounter);
        claim.setPayer(payer);
        claim.setClaimNumber("CLM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        claim.setStatus("DRAFT");
        claim.setTotalBilledAmount(totalBilled);
        claim.setCreatedAt(LocalDateTime.now());

        Claim saved = claimRepository.save(claim);
        auditLogService.log(billerId, "CLAIM", saved.getClaimId(), "CREATE", null, saved.getClaimNumber());
        return toResponse(saved);
    }

    /**
     * Validates the claim against all scrubbing rules and makes an instant decision.
     *   - All rules pass  → APPROVED  (approvedAmount = 80% of totalBilledAmount)
     *   - Any rule fails  → DENIED    (decisionReasons list populated in response)
     *
     * Only DRAFT claims can be processed. Re-processing is blocked.
     *
     * @Transactional ensures all lazy-loaded associations across scrubber + save stay in one session.
     */
    @Transactional
    public ClaimResponse scrubAndDecide(Long claimId, Long userId) {
        Claim claim = claimRepository.findByClaimIdAndIsDeletedFalse(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found: " + claimId));

        if (!claim.getStatus().equals("DRAFT")) {
            throw new BadRequestException("Claim has already been processed. Current status: " + claim.getStatus());
        }

        // validate() also recalculates and sets claim.totalBilledAmount in-place
        List<String> errors = scrubberService.validate(claim);
        String oldStatus = claim.getStatus();

        if (errors.isEmpty()) {
            claim.setStatus("APPROVED");
            BigDecimal billed = claim.getTotalBilledAmount() != null
                    ? claim.getTotalBilledAmount()
                    : BigDecimal.ZERO;
            claim.setApprovedAmount(billed.multiply(BigDecimal.valueOf(0.8)));
        } else {
            claim.setStatus("DENIED");
        }

        claimRepository.save(claim);
        recordStatusHistory(claim, oldStatus, claim.getStatus(), userId);
        auditLogService.log(userId, "CLAIM", claimId, "STATUS_CHANGE", oldStatus, claim.getStatus());

        // Auto-create denial record when claim is DENIED
        if ("DENIED".equals(claim.getStatus())) {
            denialService.autoCreateFromScrub(claim, errors);
        }

        ClaimResponse response = toResponse(claim);
        if (!errors.isEmpty()) {
            response.setDecisionReasons(errors);
        }
        return response;
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> getAllClaims() {
        return claimRepository.findByIsDeletedFalse().stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ClaimResponse getById(Long id) {
        Claim claim = claimRepository.findByClaimIdAndIsDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found: " + id));
        return toResponse(claim);
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> getByStatus(String status) {
        return claimRepository.findByStatusAndIsDeletedFalse(status)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    private void recordStatusHistory(Claim claim, String oldStatus, String newStatus, Long userId) {
        ClaimStatusHistory history = new ClaimStatusHistory();
        history.setClaim(claim);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        if (userId != null) {
            userRepository.findById(userId).ifPresent(history::setChangedBy);
        }
        history.setChangedAt(LocalDateTime.now());
        claimStatusHistoryRepository.save(history);
    }

    public ClaimResponse toResponse(Claim c) {
        ClaimResponse r = modelMapper.map(c, ClaimResponse.class);
        r.setEncounterId(c.getEncounter().getEncounterId());
        r.setPatientId(c.getEncounter().getPatient().getPatientId());
        r.setPatientName(c.getEncounter().getPatient().getName());
        r.setPayerId(c.getPayer().getPayerId());
        r.setPayerName(c.getPayer().getPayerName());
        return r;
    }
}
