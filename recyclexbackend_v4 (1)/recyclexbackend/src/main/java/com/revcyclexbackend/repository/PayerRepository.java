package com.revcyclexbackend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.revcyclexbackend.entity.Payer;

public interface PayerRepository extends JpaRepository<Payer, Long> {
    Optional<Payer> findByPayerName(String payerName);

    
}
