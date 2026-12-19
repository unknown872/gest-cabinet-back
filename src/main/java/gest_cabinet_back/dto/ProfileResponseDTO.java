package gest_cabinet_back.dto;

import gest_cabinet_back.model.Role;
import gest_cabinet_back.model.Genre;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
public class ProfileResponseDTO {
    private String nom;
    private String prenom;
    private String email;
    private Role role;
    private String telephone;
    private Genre genre;
    private String adresse;
    private LocalDate dateNaissance;
    private String numSecuSocial;
    private String signatureNumerique;
    private List<Long> specialiteIds;
}
