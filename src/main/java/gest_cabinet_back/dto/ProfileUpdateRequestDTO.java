package gest_cabinet_back.dto;

import gest_cabinet_back.model.Genre;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class ProfileUpdateRequestDTO {

    @NotBlank(message = "Le nom est obligatoire.")
    private String nom;

    @NotBlank(message = "Le prénom est obligatoire.")
    private String prenom;

    @NotBlank(message = "Le téléphone est obligatoire.")
    private String telephone;

    @NotNull(message = "Le genre est obligatoire.")
    private Genre genre;

    @NotBlank(message = "L'adresse est obligatoire.")
    private String adresse;

    @NotNull(message = "La date de naissance est obligatoire.")
    private LocalDate dateNaissance;

    private String numSecuSocial;
    private String signatureNumerique;
    private List<Long> specialiteIds;
}
