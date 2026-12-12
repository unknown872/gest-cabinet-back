package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.ReglementRequestDTO;
import gest_cabinet_back.dto.ReglementResponseDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.model.Facture;
import gest_cabinet_back.model.Reglement;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.model.StatutFacture;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.repository.FactureRepository;
import gest_cabinet_back.repository.ReglementRepository;
import gest_cabinet_back.service.ReglementService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ReglementServiceImpl implements ReglementService {

    private final ReglementRepository reglementRepository;
    private final FactureRepository factureRepository;

    @Override
    public ReglementResponseDTO enregistrerReglement(Long factureId, ReglementRequestDTO dto) {
        if (dto == null || dto.getMontant() == null || dto.getModePaiement() == null) {
            throw new BadRequestException("Le montant et le mode de paiement sont obligatoires.");
        }
        if (dto.getMontant() <= 0) {
            throw new BadRequestException("Le montant du règlement doit être strictement positif.");
        }

        Facture facture = factureRepository.findById(factureId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Facture introuvable avec l'id : " + factureId));

        if (facture.getStatut() == StatutFacture.ANNULEE) {
            throw new ConflictException("Impossible d'enregistrer un règlement sur une facture annulée.");
        }
        if (facture.getStatut() == StatutFacture.PAYEE) {
            throw new ConflictException("Cette facture est déjà intégralement payée.");
        }

        double montantTotal = round2(facture.getMontantTotal() != null ? facture.getMontantTotal() : 0.0);
        double dejaRegle = round2(facture.getMontantRegle() != null ? facture.getMontantRegle() : 0.0);
        double resteAPayer = round2(montantTotal - dejaRegle);
        double montantVerse = round2(dto.getMontant());

        if (montantVerse > resteAPayer) {
            throw new BadRequestException(
                    "Le montant du règlement (" + montantVerse + ") dépasse le reste à payer (" + resteAPayer + ").");
        }

        Reglement reglement = new Reglement();
        reglement.setDateReglement(LocalDateTime.now());
        reglement.setMontant(montantVerse);
        reglement.setModePaiement(dto.getModePaiement());
        reglement.setReference(dto.getReference() != null ? dto.getReference().trim() : null);
        reglement.setFacture(facture);

        Reglement saved = reglementRepository.save(reglement);
        facture.getReglements().add(saved);

        double nouveauMontantRegle = round2(dejaRegle + montantVerse);
        facture.setMontantRegle(nouveauMontantRegle);
        facture.setStatut(nouveauMontantRegle >= montantTotal
                ? StatutFacture.PAYEE
                : StatutFacture.PARTIELLEMENT_PAYEE);

        factureRepository.save(facture);

        return versDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReglementResponseDTO> listerReglementsParFacture(Long factureId, Utilisateur utilisateur) {
        if (utilisateur == null) {
            throw new AccessDeniedException("Utilisateur non authentifié.");
        }
        if (utilisateur.getRole() == Role.MEDECIN) {
            throw new AccessDeniedException("Accès refusé : un médecin ne peut pas consulter les règlements.");
        }

        Facture facture = factureRepository.findById(factureId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Facture introuvable avec l'id : " + factureId));

        if (utilisateur.getRole() == Role.PATIENT) {
            Long patientId = facture.getConsultation().getDossierMedical().getPatient().getId();
            if (!patientId.equals(utilisateur.getId())) {
                throw new AccessDeniedException("Accès refusé : cette facture ne vous appartient pas.");
            }
        }

        return reglementRepository.findByFactureIdOrderByDateReglementDesc(factureId).stream()
                .map(this::versDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReglementResponseDTO> listerMesReglements(Long patientId) {
        return reglementRepository.findByFactureConsultationDossierMedicalPatientIdOrderByDateReglementDesc(patientId)
                .stream()
                .map(this::versDto)
                .toList();
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private ReglementResponseDTO versDto(Reglement reglement) {
        return new ReglementResponseDTO(
                reglement.getId(),
                reglement.getDateReglement(),
                reglement.getMontant(),
                reglement.getModePaiement(),
                reglement.getReference(),
                reglement.getFacture().getId(),
                reglement.getFacture().getNumeroFacture()
        );
    }
}
