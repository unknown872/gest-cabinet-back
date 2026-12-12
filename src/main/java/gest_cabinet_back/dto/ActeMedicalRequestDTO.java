package gest_cabinet_back.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActeMedicalRequestDTO {

    @NotBlank(message = "Le code de l'acte médical est obligatoire.")
    private String code;

    @NotBlank(message = "Le libellé de l'acte médical est obligatoire.")
    private String libelle;

    private String description;

    @NotNull(message = "Le tarif de base est obligatoire.")
    @PositiveOrZero(message = "Le tarif de base doit être positif ou nul.")
    private Double tarifBase;

    private Boolean remboursable;
}
