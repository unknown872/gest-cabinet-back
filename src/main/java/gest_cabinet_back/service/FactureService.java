package gest_cabinet_back.service;

import gest_cabinet_back.dto.FactureCreateRequestDTO;
import gest_cabinet_back.dto.FactureResponseDTO;
import gest_cabinet_back.dto.LigneFactureRequestDTO;
import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.StatutFacture;
import gest_cabinet_back.model.Utilisateur;

import java.util.List;

public interface FactureService {

    FactureResponseDTO genererFacture(FactureCreateRequestDTO dto);

    FactureResponseDTO genererFactureAutomatiquePourConsultation(Consultation consultation);

    FactureResponseDTO ajouterLigne(Long factureId, LigneFactureRequestDTO dto);

    FactureResponseDTO modifierLigne(Long factureId, Long ligneId, LigneFactureRequestDTO dto);

    FactureResponseDTO supprimerLigne(Long factureId, Long ligneId);

    FactureResponseDTO annulerFacture(Long factureId);

    FactureResponseDTO consulterFacture(Long factureId, Utilisateur utilisateur);

    FactureResponseDTO consulterFactureParConsultation(Long consultationId, Utilisateur utilisateur);

    List<FactureResponseDTO> listerFactures(StatutFacture statut);

    List<FactureResponseDTO> listerFacturesMedecin(Long medecinId, StatutFacture statut);

    List<FactureResponseDTO> listerMesFactures(Long patientId, StatutFacture statut);

    byte[] genererFacturePdf(Long factureId, Utilisateur utilisateur);
}
