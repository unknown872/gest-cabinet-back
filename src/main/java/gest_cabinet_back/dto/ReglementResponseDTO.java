package gest_cabinet_back.dto;

import gest_cabinet_back.model.ModePaiement;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReglementResponseDTO {
    private Long id;
    private LocalDateTime dateReglement;
    private Double montant;
    private ModePaiement modePaiement;
    private String reference;
    private Long factureId;
    private String numeroFacture;
}
