package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.DocumentMedicalResponseDTO;
import gest_cabinet_back.dto.DossierMedicalRequestDTO;
import gest_cabinet_back.dto.DossierMedicalResponseDTO;
import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.model.DocumentMedical;
import gest_cabinet_back.model.DossierMedical;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.TypeDocument;
import gest_cabinet_back.repository.DocumentMedicalRepository;
import gest_cabinet_back.repository.DossierMedicalRepository;
import gest_cabinet_back.repository.PatientRepository;
import gest_cabinet_back.repository.RendezVousRepository;
import gest_cabinet_back.service.DossierMedicalService;
import gest_cabinet_back.service.FichierStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DossierMedicalServiceImpl implements DossierMedicalService {

    private final DossierMedicalRepository dossierMedicalRepository;
    private final DocumentMedicalRepository documentMedicalRepository;
    private final PatientRepository patientRepository;
    private final RendezVousRepository rendezVousRepository;
    private final FichierStorageService fichierStorageService;

    @Override
    public DossierMedicalResponseDTO consulterMonDossier(Long patientId) {
        return versDto(obtenirOuCreerDossier(patientId));
    }

    @Override
    public DossierMedicalResponseDTO consulterDossierPatient(Long patientId, Long medecinId) {
        return versDto(obtenirDossierPatientPrisEnCharge(patientId, medecinId));
    }

    @Override
    public DossierMedicalResponseDTO modifierDossierPatient(
            Long patientId, DossierMedicalRequestDTO dto, Long medecinId) {
        if (dto == null) {
            throw new BadRequestException("Les données du dossier médical sont obligatoires.");
        }

        DossierMedical dossier = obtenirDossierPatientPrisEnCharge(patientId, medecinId);
        dossier.setGroupeSanguin(dto.getGroupeSanguin());
        dossier.setAntecedents(dto.getAntecedents());
        dossier.setAllergies(dto.getAllergies());
        dossier.setTraitementsEnCours(dto.getTraitementsEnCours());
        return versDto(dossierMedicalRepository.save(dossier));
    }

    @Override
    public List<DocumentMedicalResponseDTO> listerMesDocuments(Long patientId) {
        DossierMedical dossier = obtenirOuCreerDossier(patientId);
        return listerDocuments(dossier);
    }

    @Override
    public List<DocumentMedicalResponseDTO> listerDocumentsPatient(Long patientId, Long medecinId) {
        return listerDocuments(obtenirDossierPatientPrisEnCharge(patientId, medecinId));
    }

    @Override
    public DocumentMedicalResponseDTO ajouterDocumentPatient(
            Long patientId, String titre, TypeDocument typeDocument, String description,
            MultipartFile fichier, Long medecinId) {
        if (titre == null || titre.isBlank()) {
            throw new BadRequestException("Le titre du document est obligatoire.");
        }
        if (typeDocument == null) {
            throw new BadRequestException("Le type du document est obligatoire.");
        }
        if (fichier == null || fichier.isEmpty()) {
            throw new BadRequestException("Le fichier à téléverser est obligatoire.");
        }

        DossierMedical dossier = obtenirDossierPatientPrisEnCharge(patientId, medecinId);
        String cheminFichier = fichierStorageService.stockerDocumentMedical(fichier);

        DocumentMedical document = new DocumentMedical();
        document.setTitre(titre.trim());
        document.setTypeDocument(typeDocument);
        document.setDateTeleversement(LocalDateTime.now());
        document.setCheminFichier(cheminFichier);
        document.setDescription(description);
        document.setDossierMedical(dossier);
        return versDto(documentMedicalRepository.save(document));
    }

    @Override
    @Transactional(readOnly = true)
    public FichierResultatDTO telechargerDocument(
            Long documentId, Long utilisateurId, boolean medecin) {
        DocumentMedical document = documentMedicalRepository.findById(documentId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Document médical introuvable avec l'id : " + documentId));
        Long patientId = document.getDossierMedical().getPatient().getId();
        if (medecin) {
            verifierPriseEnCharge(patientId, utilisateurId);
        } else if (!patientId.equals(utilisateurId)) {
            throw new AccessDeniedException("Accès refusé : ce document médical ne vous appartient pas.");
        }

        byte[] contenu = fichierStorageService.lireFichierDocumentMedical(document.getCheminFichier());
        return new FichierResultatDTO(
                contenu,
                "document_medical_" + documentId + extension(document.getCheminFichier()),
                fichierStorageService.determinerContentTypeDocumentMedical(document.getCheminFichier()));
    }

    @Override
    public void supprimerDocumentPatient(Long patientId, Long documentId, Long medecinId) {
        DossierMedical dossier = obtenirDossierPatientPrisEnCharge(patientId, medecinId);
        DocumentMedical document = documentMedicalRepository
                .findByIdAndDossierMedicalId(documentId, dossier.getId())
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Document médical introuvable avec l'id : " + documentId));

        documentMedicalRepository.delete(document);
        fichierStorageService.supprimerDocumentMedical(document.getCheminFichier());
    }

    private DossierMedical obtenirOuCreerDossier(Long patientId) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new RessourceNotFoundException(
                        "Patient introuvable avec l'id : " + patientId));
        return dossierMedicalRepository.findByPatientId(patientId)
                .orElseGet(() -> creerDossier(patient));
    }

    private DossierMedical obtenirDossierPatientPrisEnCharge(Long patientId, Long medecinId) {
        verifierPriseEnCharge(patientId, medecinId);
        return obtenirOuCreerDossier(patientId);
    }

    private void verifierPriseEnCharge(Long patientId, Long medecinId) {
        if (!patientRepository.existsById(patientId)) {
            throw new RessourceNotFoundException("Patient introuvable avec l'id : " + patientId);
        }
        if (!rendezVousRepository.existsByPatientIdAndMedecinId(patientId, medecinId)) {
            throw new AccessDeniedException(
                    "Accès refusé : aucune relation de prise en charge avec ce patient.");
        }
    }

    private DossierMedical creerDossier(Patient patient) {
        DossierMedical dossier = new DossierMedical();
        dossier.setPatient(patient);
        dossier.setDateCreation(LocalDateTime.now());
        dossier.setNumeroDossier("DM-" + patient.getId() + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        return dossierMedicalRepository.save(dossier);
    }

    private List<DocumentMedicalResponseDTO> listerDocuments(DossierMedical dossier) {
        return documentMedicalRepository
                .findByDossierMedicalIdOrderByDateTeleversementDesc(dossier.getId())
                .stream()
                .map(this::versDto)
                .toList();
    }

    private DossierMedicalResponseDTO versDto(DossierMedical dossier) {
        Patient patient = dossier.getPatient();
        return new DossierMedicalResponseDTO(
                dossier.getId(),
                dossier.getNumeroDossier(),
                dossier.getDateCreation(),
                dossier.getGroupeSanguin(),
                dossier.getAntecedents(),
                dossier.getAllergies(),
                dossier.getTraitementsEnCours(),
                patient.getId(),
                patient.getCodePatient(),
                patient.getNom(),
                patient.getPrenom());
    }

    private DocumentMedicalResponseDTO versDto(DocumentMedical document) {
        return new DocumentMedicalResponseDTO(
                document.getId(),
                document.getTitre(),
                document.getTypeDocument(),
                document.getDateTeleversement(),
                document.getDescription(),
                "/api/dossiers-medicaux/documents/" + document.getId() + "/fichier");
    }

    private String extension(String cheminFichier) {
        int point = cheminFichier.lastIndexOf('.');
        return point < 0 ? "" : cheminFichier.substring(point);
    }
}
