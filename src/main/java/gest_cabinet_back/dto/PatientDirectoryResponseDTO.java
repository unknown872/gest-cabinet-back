package gest_cabinet_back.dto;

import gest_cabinet_back.model.Genre;

import java.time.LocalDate;

public record PatientDirectoryResponseDTO(
        Long id,
        String codePatient,
        String nom,
        String prenom,
        Genre genre,
        LocalDate dateNaissance,
        String telephone,
        String email,
        boolean actif
) {
}
