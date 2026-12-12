package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.FactureCreateRequestDTO;
import gest_cabinet_back.dto.FactureResponseDTO;
import gest_cabinet_back.dto.LigneFactureRequestDTO;
import gest_cabinet_back.dto.LigneFactureResponseDTO;
import gest_cabinet_back.dto.ReglementResponseDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.model.ActeMedical;
import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.DossierMedical;
import gest_cabinet_back.model.Facture;
import gest_cabinet_back.model.LigneFacture;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Reglement;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.model.StatutConsultation;
import gest_cabinet_back.model.StatutFacture;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.repository.ActeMedicalRepository;
import gest_cabinet_back.repository.ConsultationRepository;
import gest_cabinet_back.repository.FactureRepository;
import gest_cabinet_back.repository.RendezVousRepository;
import gest_cabinet_back.service.FacturePdfService;
import gest_cabinet_back.service.FactureService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class FactureServiceImpl implements FactureService {

    private static final String CODE_ACTE_CONSULTATION_DEFAUT = "CONSULTATION";
    private static final String DESIGNATION_CONSULTATION_DEFAUT = "Consultation médicale";

    private final FactureRepository factureRepository;
    private final ConsultationRepository consultationRepository;
    private final ActeMedicalRepository acteMedicalRepository;
    private final RendezVousRepository rendezVousRepository;
    private final FacturePdfService facturePdfService;

    @Value("${app.facturation.tarif-consultation-defaut:15000.0}")
    private double tarifConsultationDefaut = 15000.0;

    @Override
    public FactureResponseDTO genererFacture(FactureCreateRequestDTO dto) {
        if (dto == null || dto.getConsultationId() == null) {
            throw new BadRequestException("L'identifiant de la consultation est obligatoire.");
        }

        Consultation consultation = consultationRepository.findById(dto.getConsultationId())
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Consultation introuvable avec l'id : " + dto.getConsultationId()));

        if (consultation.getStatut() != StatutConsultation.TERMINEE) {
            throw new ConflictException(
                    "Une facture ne peut être générée que pour une consultation terminée (statut actuel : "
                            + consultation.getStatut() + ").");
        }

        if (factureRepository.existsByConsultationId(consultation.getId())) {
            throw new ConflictException(
                    "Une facture existe déjà pour la consultation : " + consultation.getId());
        }

        Facture facture = initialiserFacture(consultation);

        if (dto.getLignes() == null || dto.getLignes().isEmpty()) {
            facture.getLignes().add(creerLigneConsultationParDefaut(facture));
        } else {
            for (LigneFactureRequestDTO ligneDto : dto.getLignes()) {
                facture.getLignes().add(construireLigne(facture, ligneDto));
            }
        }

        recalculerTotal(facture);
        return versDto(factureRepository.save(facture));
    }

    @Override
    public FactureResponseDTO genererFactureAutomatiquePourConsultation(Consultation consultation) {
        if (consultation == null || consultation.getId() == null) {
            throw new BadRequestException("La consultation est obligatoire pour générer la facture.");
        }
        if (consultation.getStatut() != StatutConsultation.TERMINEE) {
            throw new ConflictException(
                    "Impossible de générer automatiquement une facture : la consultation n'est pas terminée.");
        }

        Optional<Facture> existante = factureRepository.findByConsultationId(consultation.getId());
        if (existante.isPresent()) {
            return versDto(existante.get());
        }

        Facture facture = initialiserFacture(consultation);
        facture.getLignes().add(creerLigneConsultationParDefaut(facture));
        recalculerTotal(facture);

        return versDto(factureRepository.save(facture));
    }

    @Override
    public FactureResponseDTO ajouterLigne(Long factureId, LigneFactureRequestDTO dto) {
        Facture facture = trouverFactureModifiable(factureId);
        facture.getLignes().add(construireLigne(facture, dto));
        recalculerTotal(facture);
        return versDto(factureRepository.save(facture));
    }

    @Override
    public FactureResponseDTO modifierLigne(Long factureId, Long ligneId, LigneFactureRequestDTO dto) {
        if (dto == null) {
            throw new BadRequestException("Les données de la ligne de facture sont obligatoires.");
        }
        Facture facture = trouverFactureModifiable(factureId);

        LigneFacture ligne = facture.getLignes().stream()
                .filter(l -> l.getId() != null && l.getId().equals(ligneId))
                .findFirst()
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Ligne de facture introuvable avec l'id : " + ligneId));

        appliquerDonneesLigne(ligne, dto);
        recalculerTotal(facture);
        return versDto(factureRepository.save(facture));
    }

    @Override
    public FactureResponseDTO supprimerLigne(Long factureId, Long ligneId) {
        Facture facture = trouverFactureModifiable(factureId);

        if (facture.getLignes().size() <= 1) {
            throw new ConflictException("Une facture doit contenir au moins une ligne.");
        }

        boolean removed = facture.getLignes().removeIf(l -> l.getId() != null && l.getId().equals(ligneId));
        if (!removed) {
            throw new RessourceNotFoundException("Ligne de facture introuvable avec l'id : " + ligneId);
        }

        recalculerTotal(facture);
        return versDto(factureRepository.save(facture));
    }

    @Override
    public FactureResponseDTO annulerFacture(Long factureId) {
        Facture facture = factureRepository.findById(factureId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Facture introuvable avec l'id : " + factureId));

        if (facture.getStatut() == StatutFacture.PAYEE) {
            throw new ConflictException("Une facture déjà payée ne peut plus être annulée.");
        }
        if (facture.getStatut() == StatutFacture.PARTIELLEMENT_PAYEE
                || (facture.getMontantRegle() != null && facture.getMontantRegle() > 0)) {
            throw new ConflictException(
                    "Une facture ayant déjà reçu un règlement partiel ne peut pas être annulée.");
        }
        if (facture.getStatut() == StatutFacture.ANNULEE) {
            throw new ConflictException("Cette facture est déjà annulée.");
        }

        facture.setStatut(StatutFacture.ANNULEE);
        return versDto(factureRepository.save(facture));
    }

    @Override
    @Transactional(readOnly = true)
    public FactureResponseDTO consulterFacture(Long factureId, Utilisateur utilisateur) {
        Facture facture = factureRepository.findById(factureId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Facture introuvable avec l'id : " + factureId));

        verifierAccesFacture(facture, utilisateur);
        return versDto(facture);
    }

    @Override
    @Transactional(readOnly = true)
    public FactureResponseDTO consulterFactureParConsultation(Long consultationId, Utilisateur utilisateur) {
        Facture facture = factureRepository.findByConsultationId(consultationId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Aucune facture trouvée pour la consultation : " + consultationId));

        verifierAccesFacture(facture, utilisateur);
        return versDto(facture);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FactureResponseDTO> listerFactures(StatutFacture statut) {
        List<Facture> factures = (statut != null)
                ? factureRepository.findByStatutOrderByDateEmissionDesc(statut)
                : factureRepository.findAllByOrderByDateEmissionDesc();

        return factures.stream().map(this::versDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FactureResponseDTO> listerFacturesMedecin(Long medecinId, StatutFacture statut) {
        List<Facture> factures = (statut != null)
                ? factureRepository.findByConsultationRendezVousMedecinIdAndStatutOrderByDateEmissionDesc(medecinId, statut)
                : factureRepository.findByConsultationRendezVousMedecinIdOrderByDateEmissionDesc(medecinId);

        return factures.stream().map(this::versDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FactureResponseDTO> listerMesFactures(Long patientId, StatutFacture statut) {
        List<Facture> factures = (statut != null)
                ? factureRepository.findByConsultationDossierMedicalPatientIdAndStatutOrderByDateEmissionDesc(patientId, statut)
                : factureRepository.findByConsultationDossierMedicalPatientIdOrderByDateEmissionDesc(patientId);

        return factures.stream().map(this::versDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] genererFacturePdf(Long factureId, Utilisateur utilisateur) {
        Facture facture = factureRepository.findById(factureId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Facture introuvable avec l'id : " + factureId));

        verifierAccesFacture(facture, utilisateur);
        return facturePdfService.genererPdf(facture);
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private Facture initialiserFacture(Consultation consultation) {
        Facture facture = new Facture();
        facture.setNumeroFacture(genererNumeroFacture());
        facture.setDateEmission(LocalDateTime.now());
        facture.setConsultation(consultation);
        facture.setMontantRegle(0.0);
        facture.setMontantTotal(0.0);
        facture.setStatut(StatutFacture.NON_PAYEE);
        return facture;
    }

    private String genererNumeroFacture() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "FAC-" + datePart + "-" + suffix;
    }

    private LigneFacture creerLigneConsultationParDefaut(Facture facture) {
        LigneFacture ligne = new LigneFacture();
        ligne.setFacture(facture);
        ligne.setQuantite(1);

        Optional<ActeMedical> acteDefaut = acteMedicalRepository.findByCodeIgnoreCase(CODE_ACTE_CONSULTATION_DEFAUT);
        if (acteDefaut.isPresent()) {
            ActeMedical acte = acteDefaut.get();
            ligne.setActeMedical(acte);
            ligne.setDesignation(acte.getLibelle());
            ligne.setPrixUnitaire(acte.getTarifBase());
            ligne.setTotalLigne(round2(acte.getTarifBase()));
        } else {
            ligne.setDesignation(DESIGNATION_CONSULTATION_DEFAUT);
            ligne.setPrixUnitaire(tarifConsultationDefaut);
            ligne.setTotalLigne(round2(tarifConsultationDefaut));
        }
        return ligne;
    }

    private Facture trouverFactureModifiable(Long factureId) {
        Facture facture = factureRepository.findById(factureId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Facture introuvable avec l'id : " + factureId));

        if (facture.getStatut() != StatutFacture.NON_PAYEE) {
            throw new ConflictException(
                    "Impossible de modifier une facture au statut " + facture.getStatut()
                            + ". Seules les factures NON_PAYEE sont modifiables.");
        }
        return facture;
    }

    private LigneFacture construireLigne(Facture facture, LigneFactureRequestDTO dto) {
        if (dto == null) {
            throw new BadRequestException("Les données de la ligne de facture sont obligatoires.");
        }
        LigneFacture ligne = new LigneFacture();
        ligne.setFacture(facture);
        appliquerDonneesLigne(ligne, dto);
        return ligne;
    }

    private void appliquerDonneesLigne(LigneFacture ligne, LigneFactureRequestDTO dto) {
        int quantite = (dto.getQuantite() != null) ? dto.getQuantite() : 1;
        if (quantite < 1) {
            throw new BadRequestException("La quantité doit être au moins égale à 1.");
        }

        ActeMedical acte = null;
        if (dto.getActeMedicalId() != null) {
            acte = acteMedicalRepository.findById(dto.getActeMedicalId())
                    .orElseThrow(() -> new RessourceNotFoundException(
                            "Acte médical introuvable avec l'id : " + dto.getActeMedicalId()));
        }

        String designation = (dto.getDesignation() != null && !dto.getDesignation().isBlank())
                ? dto.getDesignation().trim()
                : (acte != null ? acte.getLibelle() : null);

        if (designation == null || designation.isBlank()) {
            throw new BadRequestException(
                    "La désignation est obligatoire lorsqu'aucun acte médical n'est sélectionné.");
        }

        Double prixUnitaire = (dto.getPrixUnitaire() != null)
                ? dto.getPrixUnitaire()
                : (acte != null ? acte.getTarifBase() : null);

        if (prixUnitaire == null || prixUnitaire < 0) {
            throw new BadRequestException("Le prix unitaire doit être renseigné et positif ou nul.");
        }

        ligne.setActeMedical(acte);
        ligne.setDesignation(designation);
        ligne.setQuantite(quantite);
        ligne.setPrixUnitaire(round2(prixUnitaire));
        ligne.setTotalLigne(round2(quantite * prixUnitaire));
    }

    private void recalculerTotal(Facture facture) {
        double total = facture.getLignes().stream()
                .mapToDouble(l -> l.getTotalLigne() != null ? l.getTotalLigne() : 0.0)
                .sum();
        facture.setMontantTotal(round2(total));
    }

    private void verifierAccesFacture(Facture facture, Utilisateur utilisateur) {
        if (utilisateur == null) {
            throw new AccessDeniedException("Utilisateur non authentifié.");
        }
        Role role = utilisateur.getRole();
        if (role == Role.ADMINISTRATEUR || role == Role.SECRETAIRE) {
            return;
        }
        if (role == Role.PATIENT) {
            Long patientId = facture.getConsultation().getDossierMedical().getPatient().getId();
            if (!patientId.equals(utilisateur.getId())) {
                throw new AccessDeniedException("Accès refusé : cette facture ne vous appartient pas.");
            }
            return;
        }
        if (role == Role.MEDECIN) {
            Long medecinId = utilisateur.getId();
            Long medecinConsultId = facture.getConsultation().getRendezVous().getMedecin().getId();
            Long patientId = facture.getConsultation().getDossierMedical().getPatient().getId();
            boolean autorise = medecinConsultId.equals(medecinId)
                    || rendezVousRepository.existsByPatientIdAndMedecinId(patientId, medecinId);
            if (!autorise) {
                throw new AccessDeniedException(
                        "Accès refusé : aucune relation de prise en charge avec ce patient.");
            }
            return;
        }
        throw new AccessDeniedException("Accès refusé.");
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private FactureResponseDTO versDto(Facture facture) {
        Consultation consultation = facture.getConsultation();
        DossierMedical dossier = consultation.getDossierMedical();
        Patient patient = dossier.getPatient();
        Medecin medecin = consultation.getRendezVous().getMedecin();

        double total = facture.getMontantTotal() != null ? facture.getMontantTotal() : 0.0;
        double regle = facture.getMontantRegle() != null ? facture.getMontantRegle() : 0.0;
        double reste = round2(Math.max(0.0, total - regle));

        List<LigneFactureResponseDTO> lignesDto = facture.getLignes().stream()
                .map(l -> new LigneFactureResponseDTO(
                        l.getId(),
                        l.getDesignation(),
                        l.getQuantite(),
                        l.getPrixUnitaire(),
                        l.getTotalLigne(),
                        l.getActeMedical() != null ? l.getActeMedical().getId() : null,
                        l.getActeMedical() != null ? l.getActeMedical().getCode() : null,
                        l.getActeMedical() != null ? l.getActeMedical().getLibelle() : null
                ))
                .toList();

        List<ReglementResponseDTO> reglementsDto = facture.getReglements().stream()
                .map(r -> new ReglementResponseDTO(
                        r.getId(),
                        r.getDateReglement(),
                        r.getMontant(),
                        r.getModePaiement(),
                        r.getReference(),
                        facture.getId(),
                        facture.getNumeroFacture()
                ))
                .toList();

        return new FactureResponseDTO(
                facture.getId(),
                facture.getNumeroFacture(),
                facture.getDateEmission(),
                total,
                regle,
                reste,
                facture.getStatut(),
                consultation.getId(),
                consultation.getDateHeure(),
                patient.getId(),
                patient.getNom(),
                patient.getPrenom(),
                dossier.getNumeroDossier(),
                medecin.getId(),
                medecin.getNom(),
                medecin.getPrenom(),
                lignesDto,
                reglementsDto
        );
    }
}
