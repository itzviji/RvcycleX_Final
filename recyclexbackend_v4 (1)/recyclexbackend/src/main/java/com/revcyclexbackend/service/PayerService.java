package com.revcyclexbackend.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.revcyclexbackend.entity.Payer;
import com.revcyclexbackend.exception.ResourceNotFoundException;
import com.revcyclexbackend.repository.PayerRepository;

import lombok.RequiredArgsConstructor;


@Service
@RequiredArgsConstructor
public class PayerService {

    private final PayerRepository payerRepository;


    public Payer getById(Long id) {
        return payerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payer not found: " + id));
    }


	public List<Payer> getAllPayers() {
		return payerRepository.findAll();
	}
}
