package com.revcyclexbackend.repository;

import com.revcyclexbackend.entity.Encounter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface EncounterRepository extends JpaRepository<Encounter, Long> {
    List<Encounter> findByIsDeletedFalse();

    @Query("SELECT e FROM Encounter e WHERE e.charged = true AND e.isDeleted = false AND NOT EXISTS (SELECT c FROM Claim c WHERE c.encounter = e AND c.isDeleted = false)")
    List<Encounter> findChargedEncountersWithoutClaim();
    Optional<Encounter> findByEncounterIdAndIsDeletedFalse(Long id);
    List<Encounter> findByPatient_PatientIdAndIsDeletedFalse(Long patientId);
    List<Encounter> findByDoctor_UserIdAndIsDeletedFalse(Long doctorId);
    // assignedCoder and status filters removed from Encounter
}
