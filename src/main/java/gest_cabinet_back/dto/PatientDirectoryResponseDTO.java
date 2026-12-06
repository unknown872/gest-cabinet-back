package gest_cabinet_back.dto;

public record PatientDirectoryResponseDTO(
        Long id,
        String codePatient,
        String nom,
        String prenom
) {
}
