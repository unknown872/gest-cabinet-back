package gest_cabinet_back.dto;

import gest_cabinet_back.model.StatutFacture;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FactureResponseDTO {
    private Long id;
    private String numeroFacture;
    private LocalDateTime dateEmission;
    private Double montantTotal;
    private Double montantRegle;
    private Double resteAPayer;
    private StatutFacture statut;
    private Long consultationId;
    private LocalDateTime dateConsultation;
    private Long patientId;
    private String patientNom;
    private String patientPrenom;
    private String numeroDossier;
    private Long medecinId;
    private String medecinNom;
    private String medecinPrenom;
    private List<LigneFactureResponseDTO> lignes;
    private List<ReglementResponseDTO> reglements;
}
