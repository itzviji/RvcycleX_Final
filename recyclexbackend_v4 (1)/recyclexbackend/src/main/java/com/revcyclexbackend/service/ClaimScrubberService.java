package com.revcyclexbackend.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revcyclexbackend.entity.ChargeEntry;
import com.revcyclexbackend.entity.Claim;
import com.revcyclexbackend.entity.Insurance;
import com.revcyclexbackend.repository.ChargeEntryRepository;
import com.revcyclexbackend.repository.IcdCptMappingRepository;
import com.revcyclexbackend.repository.InsuranceRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ClaimScrubberService {

    private final ChargeEntryRepository chargeEntryRepository;
    private final InsuranceRepository insuranceRepository;
    private final IcdCptMappingRepository icdCptMappingRepository;

    /**
     * Validates a claim against all business rules.
     * Recalculates and sets totalBilledAmount on the claim object in-place.
     * Returns a list of error messages. Empty list means the claim is valid (APPROVED).
     *
     * @Transactional ensures lazy-loaded associations (charge.icd, charge.cpt) are
     * accessible within this method without LazyInitializationException.
     */
    @Transactional(readOnly = true)
    public List<String> validate(Claim claim) {

        List<String> errors = new ArrayList<>();

        // Rule 1: Charges must exist for the encounter
        List<ChargeEntry> charges = chargeEntryRepository
                .findByEncounter_EncounterId(claim.getEncounter().getEncounterId());

        if (charges.isEmpty()) {
            errors.add("No charge entries found for this encounter");
        }

        // Recalculate total billed amount from actual charges (updates claim in-place)
        BigDecimal calculatedTotal = charges.stream()
                .map(ChargeEntry::getChargeAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        claim.setTotalBilledAmount(calculatedTotal);

        // Rule 2: Active insurance must exist for the patient
        List<Insurance> insurances = insuranceRepository
                .findByPatient_PatientIdAndIsDeletedFalse(claim.getEncounter().getPatient().getPatientId());

        if (insurances.isEmpty()) {
            errors.add("No active insurance found for this patient");
        }

        // Rule 3: Total billed amount must be > 0 (only checked when charges exist)
        if (!charges.isEmpty() && calculatedTotal.signum() <= 0) {
            errors.add("Total billed amount must be greater than zero");
        }

        for (ChargeEntry charge : charges) {

            boolean icdInvalid = charge.getIcd() == null || !charge.getIcd().getIsActive();
            boolean cptInvalid = charge.getCpt() == null || !charge.getCpt().getIsActive();

            // Rule 4: ICD and CPT codes must be active
            if (icdInvalid) {
                errors.add("ICD code is inactive or missing on charge #" + charge.getChargeId());
            }
            if (cptInvalid) {
                errors.add("CPT code is inactive or missing on charge #" + charge.getChargeId());
            }

            // Rule 5: ICD-CPT medical necessity mapping must be valid.
            // Skip if Rule 4 already flagged this charge — avoids duplicate errors for same charge.
            if (!icdInvalid && !cptInvalid) {
                boolean validMapping = icdCptMappingRepository
                        .existsByIcdCodeAndCptCodeAndIsValidTrue(
                                charge.getIcd().getIcdCode(),
                                charge.getCpt().getCptCode());
                if (!validMapping) {
                    errors.add("Diagnosis " + charge.getIcd().getIcdCode()
                            + " does not justify procedure " + charge.getCpt().getCptCode());
                }
            }
        }

        return errors;
    }
}
