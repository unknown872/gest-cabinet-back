package gest_cabinet_back.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DossierMedicalRequestDTO {

    @Size(max = 10, message = "Le groupe sanguin ne peut pas dépasser 10 caractères.")
    private String groupeSanguin;

    @Size(max = 10000, message = "Les antécédents ne peuvent pas dépasser 10000 caractères.")
    private String antecedents;

    @Size(max = 10000, message = "Les allergies ne peuvent pas dépasser 10000 caractères.")
    private String allergies;

    @Size(max = 10000, message = "Les traitements en cours ne peuvent pas dépasser 10000 caractères.")
    private String traitementsEnCours;
}
