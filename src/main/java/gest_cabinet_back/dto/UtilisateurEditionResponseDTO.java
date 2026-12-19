package gest_cabinet_back.dto;

import gest_cabinet_back.model.Genre;
import gest_cabinet_back.model.Role;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
public class UtilisateurEditionResponseDTO {
    private Long id;
    private String code;
    private String nom;
    private String prenom;
    private String email;
    private String telephone;
    private boolean actif;
    private Role role;
    private Genre genre;
    private String adresse;
    private LocalDate dateNaissance;
    private String numSecuSocial;
    private List<Long> specialiteIds;
}
