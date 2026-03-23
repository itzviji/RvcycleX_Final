package com.revcyclexbackend.repository;

import com.revcyclexbackend.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    List<Claim> findByIsDeletedFalse();
    Optional<Claim> findByClaimIdAndIsDeletedFalse(Long id);
    Optional<Claim> findByClaimNumber(String claimNumber);
    List<Claim> findByStatusAndIsDeletedFalse(String status);
    List<Claim> findByEncounter_EncounterIdAndIsDeletedFalse(Long encounterId);

    @Query("SELECT COUNT(c) FROM Claim c WHERE c.isDeleted = false")
    long countTotal();

    @Query("SELECT COUNT(c) FROM Claim c WHERE c.status = :status AND c.isDeleted = false")
    long countByStatus(@Param("status") String status);
}
