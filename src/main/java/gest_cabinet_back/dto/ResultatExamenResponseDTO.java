package gest_cabinet_back.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResultatExamenResponseDTO {

    private Long id;
    private LocalDateTime dateResultat;
    private String compteRendu;
    private String fichierJointUrl;
    private String valeursAnalyse;
    private boolean valide;
    private LocalDateTime dateValidation;
}
