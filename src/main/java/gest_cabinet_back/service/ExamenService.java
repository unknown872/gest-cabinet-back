package gest_cabinet_back.service;

import gest_cabinet_back.dto.DemandeExamenRequestDTO;
import gest_cabinet_back.dto.DemandeExamenResponseDTO;
import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.dto.ResultatExamenRequestDTO;
import gest_cabinet_back.model.StatutExamen;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ExamenService {

    // --- Actions MEDECIN ---

    DemandeExamenResponseDTO creerDemandeExamen(Long consultationId, DemandeExamenRequestDTO dto, Long medecinId);

    DemandeExamenResponseDTO modifierDemandeExamen(Long demandeId, DemandeExamenRequestDTO dto, Long medecinId);

    DemandeExamenResponseDTO changerStatutExamen(Long demandeId, StatutExamen nouveauStatut, Long medecinId);

    DemandeExamenResponseDTO annulerDemandeExamen(Long demandeId, Long medecinId);

    DemandeExamenResponseDTO saisirResultatExamen(
            Long demandeId, ResultatExamenRequestDTO dto, MultipartFile file, Long medecinId);

    DemandeExamenResponseDTO validerResultatExamen(Long demandeId, Long medecinId);

    DemandeExamenResponseDTO consulterDemandeExamenMedecin(Long demandeId, Long medecinId);

    List<DemandeExamenResponseDTO> listerDemandesParConsultation(Long consultationId, Long medecinId);

    List<DemandeExamenResponseDTO> listerDemandesParPatient(Long patientId, Long medecinId);

    List<DemandeExamenResponseDTO> listerDemandesDuMedecin(Long medecinId, StatutExamen statut);

    byte[] telechargerBonExamensPdf(Long consultationId, Long medecinId);

    // --- Actions PATIENT ---

    List<DemandeExamenResponseDTO> listerMesExamens(Long patientId);

    List<DemandeExamenResponseDTO> listerMesResultatsDisponibles(Long patientId);

    DemandeExamenResponseDTO consulterMonExamen(Long demandeId, Long patientId);

    // --- Téléchargement fichier joint résultat (Médecin & Patient autorisés) ---

    FichierResultatDTO telechargerFichierResultat(Long demandeId, Long utilisateurId, boolean isMedecin);
}
