package gest_cabinet_back.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActeMedicalResponseDTO {
    private Long id;
    private String code;
    private String libelle;
    private String description;
    private Double tarifBase;
    private Boolean remboursable;
}
