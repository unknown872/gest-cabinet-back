package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.ActeMedicalRequestDTO;
import gest_cabinet_back.dto.ActeMedicalResponseDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.model.ActeMedical;
import gest_cabinet_back.repository.ActeMedicalRepository;
import gest_cabinet_back.repository.LigneFactureRepository;
import gest_cabinet_back.service.ActeMedicalService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ActeMedicalServiceImpl implements ActeMedicalService {

    private final ActeMedicalRepository acteMedicalRepository;
    private final LigneFactureRepository ligneFactureRepository;

    @Override
    public ActeMedicalResponseDTO creerActe(ActeMedicalRequestDTO dto) {
        if (dto == null || dto.getCode() == null || dto.getCode().isBlank()
                || dto.getLibelle() == null || dto.getLibelle().isBlank()) {
            throw new BadRequestException("Le code et le libellé de l'acte médical sont obligatoires.");
        }
        if (dto.getTarifBase() == null || dto.getTarifBase() < 0) {
            throw new BadRequestException("Le tarif de base doit être positif ou nul.");
        }

        String codeNormalise = dto.getCode().trim().toUpperCase();
        if (acteMedicalRepository.existsByCodeIgnoreCase(codeNormalise)) {
            throw new ConflictException("Un acte médical existe déjà avec le code : " + codeNormalise);
        }

        ActeMedical acte = new ActeMedical();
        acte.setCode(codeNormalise);
        acte.setLibelle(dto.getLibelle().trim());
        acte.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        acte.setTarifBase(dto.getTarifBase());
        acte.setRemboursable(dto.getRemboursable() != null ? dto.getRemboursable() : Boolean.TRUE);

        return versDto(acteMedicalRepository.save(acte));
    }

    @Override
    public ActeMedicalResponseDTO modifierActe(Long id, ActeMedicalRequestDTO dto) {
        if (dto == null) {
            throw new BadRequestException("Les données de mise à jour sont obligatoires.");
        }

        ActeMedical acte = acteMedicalRepository.findById(id)
                .orElseThrow(() -> new RessourceNotFoundException("Acte médical introuvable avec l'id : " + id));

        if (dto.getCode() != null && !dto.getCode().isBlank()) {
            String nouveauCode = dto.getCode().trim().toUpperCase();
            if (!nouveauCode.equalsIgnoreCase(acte.getCode())
                    && acteMedicalRepository.existsByCodeIgnoreCase(nouveauCode)) {
                throw new ConflictException("Un acte médical existe déjà avec le code : " + nouveauCode);
            }
            acte.setCode(nouveauCode);
        }

        if (dto.getLibelle() != null && !dto.getLibelle().isBlank()) {
            acte.setLibelle(dto.getLibelle().trim());
        }

        if (dto.getDescription() != null) {
            acte.setDescription(dto.getDescription().trim());
        }

        if (dto.getTarifBase() != null) {
            if (dto.getTarifBase() < 0) {
                throw new BadRequestException("Le tarif de base doit être positif ou nul.");
            }
            acte.setTarifBase(dto.getTarifBase());
        }

        if (dto.getRemboursable() != null) {
            acte.setRemboursable(dto.getRemboursable());
        }

        return versDto(acteMedicalRepository.save(acte));
    }

    @Override
    public void supprimerActe(Long id) {
        ActeMedical acte = acteMedicalRepository.findById(id)
                .orElseThrow(() -> new RessourceNotFoundException("Acte médical introuvable avec l'id : " + id));

        if (ligneFactureRepository.existsByActeMedicalId(id)) {
            throw new ConflictException(
                    "Impossible de supprimer cet acte médical car il est référencé par des factures existantes.");
        }

        acteMedicalRepository.delete(acte);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActeMedicalResponseDTO> listerActes() {
        return acteMedicalRepository.findAllByOrderByLibelleAsc().stream()
                .map(this::versDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ActeMedicalResponseDTO consulterActe(Long id) {
        ActeMedical acte = acteMedicalRepository.findById(id)
                .orElseThrow(() -> new RessourceNotFoundException("Acte médical introuvable avec l'id : " + id));
        return versDto(acte);
    }

    private ActeMedicalResponseDTO versDto(ActeMedical acte) {
        return new ActeMedicalResponseDTO(
                acte.getId(),
                acte.getCode(),
                acte.getLibelle(),
                acte.getDescription(),
                acte.getTarifBase(),
                acte.getRemboursable()
        );
    }
}
