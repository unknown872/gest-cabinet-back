package gest_cabinet_back.service;

import gest_cabinet_back.dto.ReglementRequestDTO;
import gest_cabinet_back.dto.ReglementResponseDTO;
import gest_cabinet_back.model.Utilisateur;

import java.util.List;

public interface ReglementService {

    ReglementResponseDTO enregistrerReglement(Long factureId, ReglementRequestDTO dto);

    List<ReglementResponseDTO> listerReglementsParFacture(Long factureId, Utilisateur utilisateur);

    List<ReglementResponseDTO> listerMesReglements(Long patientId);
}
