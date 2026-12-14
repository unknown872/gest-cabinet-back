package gest_cabinet_back.service;

import gest_cabinet_back.dto.DocumentMedicalResponseDTO;
import gest_cabinet_back.dto.DossierMedicalRequestDTO;
import gest_cabinet_back.dto.DossierMedicalResponseDTO;
import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.model.TypeDocument;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface DossierMedicalService {

    DossierMedicalResponseDTO consulterMonDossier(Long patientId);

    DossierMedicalResponseDTO consulterDossierPatient(Long patientId, Long medecinId);

    DossierMedicalResponseDTO modifierDossierPatient(
            Long patientId, DossierMedicalRequestDTO dto, Long medecinId);

    List<DocumentMedicalResponseDTO> listerMesDocuments(Long patientId);

    List<DocumentMedicalResponseDTO> listerDocumentsPatient(Long patientId, Long medecinId);

    DocumentMedicalResponseDTO ajouterDocumentPatient(
            Long patientId, String titre, TypeDocument typeDocument, String description,
            MultipartFile fichier, Long medecinId);

    FichierResultatDTO telechargerDocument(Long documentId, Long utilisateurId, boolean medecin);

    void supprimerDocumentPatient(Long patientId, Long documentId, Long medecinId);
}
