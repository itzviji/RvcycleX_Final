package com.revcyclexbackend.service;

import com.revcyclexbackend.dto.request.PatientInsuranceRequest;
import com.revcyclexbackend.dto.response.PatientInsuranceResponse;
import com.revcyclexbackend.dto.response.PatientResponse;
import com.revcyclexbackend.entity.*;
import com.revcyclexbackend.exception.BadRequestException;
import com.revcyclexbackend.exception.ResourceNotFoundException;
import com.revcyclexbackend.repository.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PatientService {

    private final PatientRepository patientRepository;
    private final InsuranceRepository insuranceRepository;
    private final PayerRepository payerRepository;
    private final AuditLogService auditLogService;

    /*
     ---------------------------------------------------------
     REGISTER PATIENT + INSURANCE (UNCHANGED)
     ---------------------------------------------------------
    */

    public PatientInsuranceResponse registerPatientWithInsurance(
            PatientInsuranceRequest request,
            Long createdBy) {

        if (patientRepository.existsByNameAndDobAndPhone(
                request.getName(),
                request.getDob(),
                request.getPhone())) {

            throw new BadRequestException("Patient already registered");
        }

        Patient patient = new Patient();
        patient.setName(request.getName());
        patient.setDob(request.getDob());
        patient.setGender(request.getGender());
        patient.setPhone(request.getPhone());
        patient.setEmail(request.getEmail());
        patient.setAddress(request.getAddress());
        patient.setCreatedBy(createdBy);
        patient.setUpdatedBy(createdBy);
        patient.setCreatedAt(LocalDateTime.now());
        patient.setUpdatedAt(LocalDateTime.now());

        Patient savedPatient = patientRepository.save(patient);

        Payer payer = payerRepository
                .findByPayerName(request.getPayerName())
                .orElseGet(() -> payerRepository.save(new Payer(request.getPayerName())));

        if (insuranceRepository.findByPolicyNumber(request.getPolicyNumber()).isPresent()) {
            throw new BadRequestException("Policy already exists");
        }

        Insurance insurance = new Insurance();
        insurance.setPatient(savedPatient);
        insurance.setPayer(payer);
        insurance.setPolicyNumber(request.getPolicyNumber());
        insurance.setCoverageDetails(request.getCoverageDetails());
        insurance.setCoverageLimit(request.getCoverageLimit());
        insurance.setEligibilityStatus(request.getEligibilityStatus());
        insurance.setCreatedAt(LocalDateTime.now());

        Insurance savedInsurance = insuranceRepository.save(insurance);

        auditLogService.log(
                createdBy,
                "PATIENT",
                savedPatient.getPatientId(),
                "CREATE",
                null,
                savedPatient.getName()
        );

        return mapToResponse(savedPatient, savedInsurance, payer);
    }

    /*
     ---------------------------------------------------------
     UPDATE PATIENT + INSURANCE
     ---------------------------------------------------------
    */

    public PatientInsuranceResponse updatePatientWithInsurance(
            Long patientId,
            PatientInsuranceRequest request,
            Long updatedBy) {

        Patient patient = patientRepository
                .findByPatientIdAndIsDeletedFalse(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        // UPDATE PATIENT
        patient.setName(request.getName());
        patient.setDob(request.getDob());
        patient.setGender(request.getGender());
        patient.setPhone(request.getPhone());
        patient.setEmail(request.getEmail());
        patient.setAddress(request.getAddress());
        patient.setUpdatedBy(updatedBy);
        patient.setUpdatedAt(LocalDateTime.now());

        Patient savedPatient = patientRepository.save(patient);

        /*
         FIND EXISTING INSURANCE
        */
        Insurance insurance = insuranceRepository
                .findFirstByPatient_PatientIdAndIsDeletedFalse(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Insurance not found"));

        /*
         FIND OR CREATE PAYER
        */
        Payer payer = payerRepository
                .findByPayerName(request.getPayerName())
                .orElseGet(() -> payerRepository.save(new Payer(request.getPayerName())));

        /*
         UPDATE SAME ROW
        */
        insurance.setPayer(payer);
        insurance.setPolicyNumber(request.getPolicyNumber());
        insurance.setCoverageDetails(request.getCoverageDetails());
        insurance.setCoverageLimit(request.getCoverageLimit());
        insurance.setEligibilityStatus(request.getEligibilityStatus());
        

        Insurance savedInsurance = insuranceRepository.save(insurance);

        auditLogService.log(
                updatedBy,
                "PATIENT",
                patientId,
                "UPDATE",
                null,
                savedPatient.getName()
        );

        return mapToResponse(savedPatient, savedInsurance, payer);
    }
    /*
     ---------------------------------------------------------
     GET ALL PATIENTS
     ---------------------------------------------------------
    */

    public List<PatientResponse> getAllPatients() {
        return patientRepository.findByIsDeletedFalse()
                .stream()
                .map(this::toPatientResponse)
                .collect(Collectors.toList());
    }

    /*
     ---------------------------------------------------------
     GET PATIENT BY ID
     ---------------------------------------------------------
    */

    public PatientResponse getPatientById(Long id) {

        Patient patient = patientRepository
                .findByPatientIdAndIsDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        return toPatientResponse(patient);
    }

    /*
     ---------------------------------------------------------
     DELETE PATIENT
     ---------------------------------------------------------
    */

    public void deletePatient(Long id, Long deletedBy) {

        Patient patient = patientRepository
                .findByPatientIdAndIsDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        patient.setIsDeleted(true);
        patient.setUpdatedBy(deletedBy);

        patientRepository.save(patient);
    }

    /*
     ---------------------------------------------------------
     RESPONSE MAPPERS
     ---------------------------------------------------------
    */

    private PatientInsuranceResponse mapToResponse(
            Patient patient,
            Insurance insurance,
            Payer payer) {

        PatientInsuranceResponse r = new PatientInsuranceResponse();

        r.setPatientId(patient.getPatientId());
        r.setName(patient.getName());
        r.setDob(patient.getDob());
        r.setGender(patient.getGender());
        r.setPhone(patient.getPhone());
        r.setEmail(patient.getEmail());
        r.setAddress(patient.getAddress());

        r.setPayerId(payer.getPayerId());
        r.setPayerName(payer.getPayerName());

        r.setInsuranceId(insurance.getInsuranceId());
        r.setPolicyNumber(insurance.getPolicyNumber());
        r.setCoverageDetails(insurance.getCoverageDetails());
        r.setCoverageLimit(insurance.getCoverageLimit());
        r.setEligibilityStatus(insurance.getEligibilityStatus());
       

        r.setCreatedAt(patient.getCreatedAt());

        return r;
    }

    private PatientResponse toPatientResponse(Patient p) {

        PatientResponse r = new PatientResponse();

        r.setPatientId(p.getPatientId());
        r.setName(p.getName());
        r.setDob(p.getDob());
        r.setGender(p.getGender());
        r.setPhone(p.getPhone());
        r.setEmail(p.getEmail());
        r.setAddress(p.getAddress());
        r.setVisitedDoctor(p.getVisitedDoctor());
        r.setCreatedAt(p.getCreatedAt());

        return r;
    }
}