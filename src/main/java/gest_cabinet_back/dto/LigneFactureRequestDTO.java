package gest_cabinet_back.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LigneFactureRequestDTO {

    private Long acteMedicalId;

    private String designation;

    @NotNull(message = "La quantité est obligatoire.")
    @Min(value = 1, message = "La quantité doit être au moins égale à 1.")
    private Integer quantite;

    @PositiveOrZero(message = "Le prix unitaire doit être positif ou nul.")
    private Double prixUnitaire;
}
