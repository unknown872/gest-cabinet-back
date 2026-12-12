package gest_cabinet_back.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LigneFactureResponseDTO {
    private Long id;
    private String designation;
    private Integer quantite;
    private Double prixUnitaire;
    private Double totalLigne;
    private Long acteMedicalId;
    private String acteMedicalCode;
    private String acteMedicalLibelle;
}
