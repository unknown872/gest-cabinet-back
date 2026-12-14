package gest_cabinet_back.service;

import gest_cabinet_back.dto.ActeMedicalRequestDTO;
import gest_cabinet_back.dto.ActeMedicalResponseDTO;

import java.util.List;

public interface ActeMedicalService {

    ActeMedicalResponseDTO creerActe(ActeMedicalRequestDTO dto);

    ActeMedicalResponseDTO modifierActe(Long id, ActeMedicalRequestDTO dto);

    void supprimerActe(Long id);

    List<ActeMedicalResponseDTO> listerActes();

    ActeMedicalResponseDTO consulterActe(Long id);
}
