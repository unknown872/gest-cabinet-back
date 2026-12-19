package gest_cabinet_back.service;

import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.dto.UtilisateurEditionResponseDTO;
import gest_cabinet_back.dto.UtilisateurModificationRequestDTO;
import gest_cabinet_back.dto.UtilisateurResponseDTO;


import java.util.List;

public interface UtilisateurService {

    List<UtilisateurResponseDTO> listerTous();

    UtilisateurResponseDTO consulterParId(Long id);

    UtilisateurEditionResponseDTO consulterPourModification(Long id);

    UtilisateurResponseDTO creer(UtilisateurRequestDTO dto);

    UtilisateurResponseDTO modifier(Long id, UtilisateurRequestDTO dto);

    UtilisateurEditionResponseDTO modifierPourAdministration(
            Long id, UtilisateurModificationRequestDTO dto);

    void desactiver(Long id);

    UtilisateurResponseDTO reactiver(Long id);

}
