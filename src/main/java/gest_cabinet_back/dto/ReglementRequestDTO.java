package gest_cabinet_back.dto;

import gest_cabinet_back.model.ModePaiement;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReglementRequestDTO {

    @NotNull(message = "Le montant du règlement est obligatoire.")
    @Positive(message = "Le montant du règlement doit être strictement positif.")
    private Double montant;

    @NotNull(message = "Le mode de paiement est obligatoire.")
    private ModePaiement modePaiement;

    private String reference;
}
