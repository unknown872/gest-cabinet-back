package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.DemandeExamenRequestDTO;
import gest_cabinet_back.dto.DemandeExamenResponseDTO;
import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.dto.ResultatExamenRequestDTO;
import gest_cabinet_back.dto.ResultatExamenResponseDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.DemandeExamen;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.ResultatExamen;
import gest_cabinet_back.model.StatutConsultation;
import gest_cabinet_back.model.StatutExamen;
import gest_cabinet_back.repository.ConsultationRepository;
import gest_cabinet_back.repository.DemandeExamenRepository;
import gest_cabinet_back.repository.PatientRepository;
import gest_cabinet_back.repository.RendezVousRepository;
import gest_cabinet_back.repository.ResultatExamenRepository;
import gest_cabinet_back.service.ExamenPdfService;
import gest_cabinet_back.service.ExamenService;
import gest_cabinet_back.service.FichierStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ExamenServiceImpl implements ExamenService {

    private final DemandeExamenRepository demandeExamenRepository;
    private final ResultatExamenRepository resultatExamenRepository;
    private final ConsultationRepository consultationRepository;
    private final PatientRepository patientRepository;
    private final RendezVousRepository rendezVousRepository;
    private final ExamenPdfService examenPdfService;
    private final FichierStorageService fichierStorageService;

    // ----------------------------------------------------------------
    // Actions MEDECIN
    // ----------------------------------------------------------------

    @Override
    public DemandeExamenResponseDTO creerDemandeExamen(
            Long consultationId, DemandeExamenRequestDTO dto, Long medecinId) {
        if (dto == null || dto.getTypeExamen() == null || dto.getTypeExamen().isBlank()) {
            throw new BadRequestException("Le type d'examen est obligatoire.");
        }

        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Consultation introuvable avec l'id : " + consultationId));

        if (!consultation.getRendezVous().getMedecin().getId().equals(medecinId)) {
            throw new AccessDeniedException(
                    "Accès refusé : vous n'êtes pas le médecin ayant réalisé cette consultation.");
        }

        if (consultation.getStatut() != StatutConsultation.EN_COURS) {
            throw new ConflictException(
                    "Impossible de créer une demande d'examen : la consultation doit être au statut EN_COURS (statut actuel : "
                            + consultation.getStatut() + ").");
        }

        DemandeExamen demande = new DemandeExamen();
        demande.setConsultation(consultation);
        demande.setTypeExamen(dto.getTypeExamen().trim());
        demande.setConsignes(dto.getConsignes());
        demande.setDateDemande(LocalDateTime.now());
        demande.setStatut(StatutExamen.EN_ATTENTE);

        return versResponseDTO(demandeExamenRepository.save(demande), true);
    }

    @Override
    public DemandeExamenResponseDTO modifierDemandeExamen(
            Long demandeId, DemandeExamenRequestDTO dto, Long medecinId) {
        if (dto == null || dto.getTypeExamen() == null || dto.getTypeExamen().isBlank()) {
            throw new BadRequestException("Le type d'examen est obligatoire.");
        }

        DemandeExamen demande = trouverDemandeEtVerifierMedecinPrescripteur(demandeId, medecinId);

        if (demande.getStatut() == StatutExamen.TERMINE || demande.getStatut() == StatutExamen.ANNULE) {
            throw new ConflictException(
                    "Impossible de modifier une demande d'examen au statut " + demande.getStatut() + ".");
        }

        demande.setTypeExamen(dto.getTypeExamen().trim());
        demande.setConsignes(dto.getConsignes());

        return versResponseDTO(demandeExamenRepository.save(demande), true);
    }

    @Override
    public DemandeExamenResponseDTO changerStatutExamen(
            Long demandeId, StatutExamen nouveauStatut, Long medecinId) {
        if (nouveauStatut == null) {
            throw new BadRequestException("Le nouveau statut d'examen est obligatoire.");
        }

        DemandeExamen demande = trouverDemandeEtVerifierMedecinPrescripteur(demandeId, medecinId);
        StatutExamen statutActuel = demande.getStatut();

        if (statutActuel == nouveauStatut) {
            throw new ConflictException("La demande d'examen est déjà au statut " + nouveauStatut + ".");
        }

        boolean transitionValide = switch (statutActuel) {
            case EN_ATTENTE -> nouveauStatut == StatutExamen.EN_COURS || nouveauStatut == StatutExamen.ANNULE;
            case EN_COURS -> nouveauStatut == StatutExamen.TERMINE || nouveauStatut == StatutExamen.ANNULE;
            case TERMINE, ANNULE -> false;
        };

        if (!transitionValide) {
            throw new ConflictException(
                    "Transition de statut non autorisée : " + statutActuel + " -> " + nouveauStatut + " (RG19).");
        }

        demande.setStatut(nouveauStatut);
        return versResponseDTO(demandeExamenRepository.save(demande), true);
    }

    @Override
    public DemandeExamenResponseDTO annulerDemandeExamen(Long demandeId, Long medecinId) {
        return changerStatutExamen(demandeId, StatutExamen.ANNULE, medecinId);
    }

    @Override
    public DemandeExamenResponseDTO saisirResultatExamen(
            Long demandeId, ResultatExamenRequestDTO dto, MultipartFile file, Long medecinId) {
        if (dto == null
                || dto.getCompteRendu() == null || dto.getCompteRendu().isBlank()
                || dto.getValeursAnalyse() == null || dto.getValeursAnalyse().isBlank()) {
            throw new BadRequestException("Le compte rendu et les valeurs d'analyse sont obligatoires.");
        }

        DemandeExamen demande = trouverDemandeEtVerifierMedecinPrescripteur(demandeId, medecinId);

        if (demande.getStatut() == StatutExamen.ANNULE) {
            throw new ConflictException("Impossible de saisir un résultat pour une demande d'examen annulée.");
        }

        ResultatExamen resultat = demande.getResultat();
        if (resultat != null && resultat.isValide()) {
            throw new ConflictException(
                    "Impossible de modifier un résultat d'examen déjà validé (RG20).");
        }

        if (resultat == null) {
            resultat = new ResultatExamen();
            resultat.setValide(false);
        }

        resultat.setDateResultat(LocalDateTime.now());
        resultat.setCompteRendu(dto.getCompteRendu().trim());
        resultat.setValeursAnalyse(dto.getValeursAnalyse().trim());

        String ancienNomFichier = null;
        if (file != null && !file.isEmpty()) {
            ancienNomFichier = extraireNomFichierLocal(demandeId, resultat.getFichierJointUrl());
            String nouveauNomFichier = fichierStorageService.stockerFichierResultatExamen(demandeId, file);
            resultat.setFichierJointUrl(construireUrlFichierResultat(demandeId, nouveauNomFichier));
        } else if (dto.getFichierJointUrl() != null && !dto.getFichierJointUrl().isBlank()) {
            resultat.setFichierJointUrl(dto.getFichierJointUrl().trim());
        }

        demande.attacherResultat(resultat);
        demande.marquerComplete();

        resultatExamenRepository.save(resultat);
        DemandeExamen saved = demandeExamenRepository.save(demande);

        if (ancienNomFichier != null) {
            fichierStorageService.supprimerFichierSiPresent(ancienNomFichier);
        }

        return versResponseDTO(saved, true);
    }

    @Override
    public DemandeExamenResponseDTO validerResultatExamen(Long demandeId, Long medecinId) {
        DemandeExamen demande = trouverDemandeEtVerifierMedecinPrescripteur(demandeId, medecinId);

        ResultatExamen resultat = demande.getResultat();
        if (resultat == null) {
            throw new ConflictException(
                    "Impossible de valider : aucun résultat n'a encore été saisi pour cet examen.");
        }
        if (resultat.isValide()) {
            throw new ConflictException("Ce résultat d'examen est déjà validé (RG20).");
        }

        resultat.setValide(true);
        resultat.setDateValidation(LocalDateTime.now());
        demande.marquerComplete();

        resultatExamenRepository.save(resultat);
        return versResponseDTO(demandeExamenRepository.save(demande), true);
    }

    @Override
    @Transactional(readOnly = true)
    public DemandeExamenResponseDTO consulterDemandeExamenMedecin(Long demandeId, Long medecinId) {
        DemandeExamen demande = demandeExamenRepository.findById(demandeId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Demande d'examen introuvable avec l'id : " + demandeId));

        Long patientId = demande.getConsultation().getDossierMedical().getPatient().getId();
        if (!rendezVousRepository.existsByPatientIdAndMedecinId(patientId, medecinId)) {
            throw new AccessDeniedException(
                    "Accès refusé : aucune relation de prise en charge avec ce patient (RG11).");
        }

        return versResponseDTO(demande, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeExamenResponseDTO> listerDemandesParConsultation(Long consultationId, Long medecinId) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Consultation introuvable avec l'id : " + consultationId));

        Long patientId = consultation.getDossierMedical().getPatient().getId();
        if (!rendezVousRepository.existsByPatientIdAndMedecinId(patientId, medecinId)) {
            throw new AccessDeniedException(
                    "Accès refusé : aucune relation de prise en charge avec ce patient (RG11).");
        }

        return demandeExamenRepository.findByConsultationIdOrderByDateDemandeDesc(consultationId).stream()
                .map(d -> versResponseDTO(d, true))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeExamenResponseDTO> listerDemandesParPatient(Long patientId, Long medecinId) {
        if (!patientRepository.existsById(patientId)) {
            throw new RessourceNotFoundException("Patient introuvable avec l'id : " + patientId);
        }

        if (!rendezVousRepository.existsByPatientIdAndMedecinId(patientId, medecinId)) {
            throw new AccessDeniedException(
                    "Accès refusé : aucune relation de prise en charge avec ce patient (RG11).");
        }

        return demandeExamenRepository.findByPatientId(patientId).stream()
                .map(d -> versResponseDTO(d, true))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeExamenResponseDTO> listerDemandesDuMedecin(Long medecinId, StatutExamen statut) {
        List<DemandeExamen> demandes = (statut != null)
                ? demandeExamenRepository.findByMedecinIdAndStatut(medecinId, statut)
                : demandeExamenRepository.findByMedecinId(medecinId);

        return demandes.stream()
                .map(d -> versResponseDTO(d, true))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] telechargerBonExamensPdf(Long consultationId, Long medecinId) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Consultation introuvable avec l'id : " + consultationId));

        Long patientId = consultation.getDossierMedical().getPatient().getId();
        if (!rendezVousRepository.existsByPatientIdAndMedecinId(patientId, medecinId)) {
            throw new AccessDeniedException(
                    "Accès refusé : aucune relation de prise en charge avec ce patient (RG11).");
        }

        List<DemandeExamen> demandesEnAttente = demandeExamenRepository
                .findByConsultationIdAndStatutOrderByDateDemandeDesc(consultationId, StatutExamen.EN_ATTENTE);

        if (demandesEnAttente.isEmpty()) {
            throw new ConflictException(
                    "Aucune demande d'examen en attente pour la consultation : " + consultationId);
        }

        return examenPdfService.genererBonExamensPdf(consultation, demandesEnAttente);
    }

    // ----------------------------------------------------------------
    // Actions PATIENT
    // ----------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<DemandeExamenResponseDTO> listerMesExamens(Long patientId) {
        return demandeExamenRepository.findByPatientId(patientId).stream()
                .map(d -> versResponseDTO(d, false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeExamenResponseDTO> listerMesResultatsDisponibles(Long patientId) {
        return demandeExamenRepository.findResultatsValidesByPatientId(patientId).stream()
                .map(d -> versResponseDTO(d, false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DemandeExamenResponseDTO consulterMonExamen(Long demandeId, Long patientId) {
        DemandeExamen demande = demandeExamenRepository.findById(demandeId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Demande d'examen introuvable avec l'id : " + demandeId));

        if (!demande.getConsultation().getDossierMedical().getPatient().getId().equals(patientId)) {
            throw new AccessDeniedException("Accès refusé : cet examen ne vous appartient pas.");
        }

        return versResponseDTO(demande, false);
    }

    // ----------------------------------------------------------------
    // Téléchargement fichier joint résultat
    // ----------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public FichierResultatDTO telechargerFichierResultat(Long demandeId, Long utilisateurId, boolean isMedecin) {
        DemandeExamen demande = demandeExamenRepository.findById(demandeId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Demande d'examen introuvable avec l'id : " + demandeId));

        Long patientId = demande.getConsultation().getDossierMedical().getPatient().getId();

        if (isMedecin) {
            if (!rendezVousRepository.existsByPatientIdAndMedecinId(patientId, utilisateurId)) {
                throw new AccessDeniedException(
                        "Accès refusé : aucune relation de prise en charge avec ce patient (RG11).");
            }
        } else {
            if (!patientId.equals(utilisateurId)) {
                throw new AccessDeniedException("Accès refusé : cet examen ne vous appartient pas.");
            }
        }

        ResultatExamen resultat = demande.getResultat();
        if (resultat == null || resultat.getFichierJointUrl() == null || resultat.getFichierJointUrl().isBlank()) {
            throw new RessourceNotFoundException("Aucun fichier joint n'est associé à ce résultat d'examen.");
        }

        if (!isMedecin && !resultat.isValide()) {
            throw new ConflictException(
                    "Le fichier du résultat n'est disponible qu'après validation par le médecin (RG20).");
        }

        String nomFichier = extraireNomFichierLocal(demandeId, resultat.getFichierJointUrl());
        if (nomFichier == null) {
            throw new BadRequestException(
                    "Le fichier joint correspond à une ressource externe : " + resultat.getFichierJointUrl());
        }

        byte[] contenu = fichierStorageService.lireFichierResultatExamen(nomFichier);
        String contentType = fichierStorageService.determinerContentType(nomFichier);
        return new FichierResultatDTO(contenu, nomFichier, contentType);
    }

    // ----------------------------------------------------------------
    // Helpers & Mappers
    // ----------------------------------------------------------------

    private DemandeExamen trouverDemandeEtVerifierMedecinPrescripteur(Long demandeId, Long medecinId) {
        DemandeExamen demande = demandeExamenRepository.findById(demandeId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Demande d'examen introuvable avec l'id : " + demandeId));

        if (!demande.getConsultation().getRendezVous().getMedecin().getId().equals(medecinId)) {
            throw new AccessDeniedException(
                    "Accès refusé : seul le médecin prescripteur peut effectuer cette opération.");
        }

        return demande;
    }

    private DemandeExamenResponseDTO versResponseDTO(DemandeExamen d, boolean inclureResultatNonValide) {
        DemandeExamenResponseDTO dto = new DemandeExamenResponseDTO();
        dto.setId(d.getId());
        dto.setTypeExamen(d.getTypeExamen());
        dto.setDateDemande(d.getDateDemande());
        dto.setConsignes(d.getConsignes());
        dto.setStatut(d.getStatut());

        if (d.getConsultation() != null) {
            dto.setConsultationId(d.getConsultation().getId());

            if (d.getConsultation().getRendezVous() != null
                    && d.getConsultation().getRendezVous().getMedecin() != null) {
                Medecin medecin = d.getConsultation().getRendezVous().getMedecin();
                dto.setMedecinId(medecin.getId());
                dto.setNomMedecin(medecin.getNom());
                dto.setPrenomMedecin(medecin.getPrenom());
            }

            if (d.getConsultation().getDossierMedical() != null
                    && d.getConsultation().getDossierMedical().getPatient() != null) {
                Patient patient = d.getConsultation().getDossierMedical().getPatient();
                dto.setPatientId(patient.getId());
                dto.setNomPatient(patient.getNom());
                dto.setPrenomPatient(patient.getPrenom());
                dto.setNumeroDossier(d.getConsultation().getDossierMedical().getNumeroDossier());
            }
        }

        // RG20 : Le résultat n'est visible par le patient qu'après validation explicite par le médecin
        if (d.getResultat() != null && (inclureResultatNonValide || d.getResultat().isValide())) {
            ResultatExamen r = d.getResultat();
            dto.setResultat(new ResultatExamenResponseDTO(
                    r.getId(),
                    r.getDateResultat(),
                    r.getCompteRendu(),
                    r.getFichierJointUrl(),
                    r.getValeursAnalyse(),
                    r.isValide(),
                    r.getDateValidation()
            ));
        }

        return dto;
    }

    private String construireUrlFichierResultat(Long demandeId, String nomFichier) {
        return "/api/examens/" + demandeId + "/resultat/fichier/" + nomFichier;
    }

    private String extraireNomFichierLocal(Long demandeId, String fichierJointUrl) {
        if (fichierJointUrl == null || fichierJointUrl.isBlank()) {
            return null;
        }
        String prefix = "/api/examens/" + demandeId + "/resultat/fichier/";
        if (fichierJointUrl.startsWith(prefix) && fichierJointUrl.length() > prefix.length()) {
            return fichierJointUrl.substring(prefix.length());
        }
        return null;
    }
}
