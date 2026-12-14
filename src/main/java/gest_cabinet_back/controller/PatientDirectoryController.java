package gest_cabinet_back.controller;

import gest_cabinet_back.dto.PatientDirectoryResponseDTO;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.repository.PatientRepository;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/patients")
@RequiredArgsConstructor
public class PatientDirectoryController {

    private final PatientRepository patientRepository;

    @Operation(summary = "Lister les patients et leurs coordonnées pour la secrétaire")
    @PreAuthorize("hasRole('SECRETAIRE')")
    @GetMapping("/secretaire")
    @Transactional(readOnly = true)
    public List<PatientDirectoryResponseDTO> listerPatientsPourSecretaire() {
        return patientRepository.findAll().stream()
                .sorted(Comparator.comparing(Patient::getNom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Patient::getPrenom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Patient::getId))
                .map(patient -> new PatientDirectoryResponseDTO(
                        patient.getId(),
                        patient.getCodePatient(),
                        patient.getNom(),
                        patient.getPrenom(),
                        patient.getGenre(),
                        patient.getDateNaissance(),
                        patient.getTelephone(),
                        patient.getEmail(),
                        patient.isActif()))
                .toList();
    }
}
