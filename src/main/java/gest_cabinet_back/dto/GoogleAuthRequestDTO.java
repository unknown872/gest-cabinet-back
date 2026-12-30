package gest_cabinet_back.dto;
import gest_cabinet_back.model.Genre;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
@Getter @Setter
public class GoogleAuthRequestDTO {
 @NotBlank private String credential;
 private String nom; private String prenom; private String telephone; private Genre genre; private String adresse; private LocalDate dateNaissance;
 public boolean hasProfileDetails() { return nom != null || prenom != null || telephone != null || genre != null || adresse != null || dateNaissance != null; }
 public boolean hasCompleteProfile() { return nom != null && !nom.isBlank() && prenom != null && !prenom.isBlank() && telephone != null && !telephone.isBlank() && genre != null && adresse != null && !adresse.isBlank() && dateNaissance != null; }
}
