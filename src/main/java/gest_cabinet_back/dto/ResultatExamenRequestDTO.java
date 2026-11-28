package gest_cabinet_back.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResultatExamenRequestDTO {

    @NotBlank(message = "Le compte rendu est obligatoire.")
    private String compteRendu;

    @NotBlank(message = "Les valeurs d'analyse sont obligatoires.")
    private String valeursAnalyse;

    private String fichierJointUrl;
}
