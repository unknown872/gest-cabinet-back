package gest_cabinet_back.dto;

import gest_cabinet_back.model.StatutExamen;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DemandeExamenResponseDTO {

    private Long id;
    private String typeExamen;
    private LocalDateTime dateDemande;
    private String consignes;
    private StatutExamen statut;

    private Long consultationId;
    private Long medecinId;
    private String nomMedecin;
    private String prenomMedecin;

    private Long patientId;
    private String nomPatient;
    private String prenomPatient;
    private String numeroDossier;

    private ResultatExamenResponseDTO resultat;
}
