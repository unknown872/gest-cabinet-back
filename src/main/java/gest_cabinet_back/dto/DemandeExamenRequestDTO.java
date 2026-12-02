package gest_cabinet_back.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DemandeExamenRequestDTO {

    @NotBlank(message = "Le type d'examen est obligatoire.")
    private String typeExamen;

    private String consignes;
}
