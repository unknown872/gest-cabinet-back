package gest_cabinet_back.controller;

import gest_cabinet_back.dto.DemandeExamenRequestDTO;
import gest_cabinet_back.dto.DemandeExamenResponseDTO;
import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.dto.ResultatExamenRequestDTO;
import gest_cabinet_back.model.StatutExamen;
import gest_cabinet_back.security.CustomUserDetails;
import gest_cabinet_back.service.ExamenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/examens")
@RequiredArgsConstructor
@Tag(name = "Examens", description = "Gestion des demandes d'examens et résultats (Module M6)")
public class ExamenController {

    private final ExamenService examenService;

    // ================================================================
    // Actions MEDECIN
    // ================================================================

    @Operation(summary = "Créer une demande d'examen pour une consultation en cours (M6.1 / M6.2)")
    @PreAuthorize("hasRole('MEDECIN')")
    @PostMapping("/consultation/{consultationId}")
    public ResponseEntity<DemandeExamenResponseDTO> creerDemandeExamen(
            @PathVariable Long consultationId,
            @Valid @RequestBody DemandeExamenRequestDTO dto,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(examenService.creerDemandeExamen(consultationId, dto, medecinId));
    }

    @Operation(summary = "Modifier une demande d'examen non terminée ni annulée")
    @PreAuthorize("hasRole('MEDECIN')")
    @PutMapping("/{id}")
    public ResponseEntity<DemandeExamenResponseDTO> modifierDemandeExamen(
            @PathVariable Long id,
            @Valid @RequestBody DemandeExamenRequestDTO dto,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.modifierDemandeExamen(id, dto, medecinId));
    }

    @Operation(summary = "Mettre à jour le statut d'une demande d'examen (M6.3 / RG19)")
    @PreAuthorize("hasRole('MEDECIN')")
    @PatchMapping("/{id}/statut")
    public ResponseEntity<DemandeExamenResponseDTO> changerStatutExamen(
            @PathVariable Long id,
            @RequestParam StatutExamen statut,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.changerStatutExamen(id, statut, medecinId));
    }

    @Operation(summary = "Annuler une demande d'examen (RG19)")
    @PreAuthorize("hasRole('MEDECIN')")
    @PatchMapping("/{id}/annuler")
    public ResponseEntity<DemandeExamenResponseDTO> annulerDemandeExamen(
            @PathVariable Long id,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.annulerDemandeExamen(id, medecinId));
    }

    @Operation(summary = "Saisir ou mettre à jour les résultats d'un examen avec fichier joint optionnel (M6.4)")
    @PreAuthorize("hasRole('MEDECIN')")
    @PutMapping(value = "/{id}/resultat", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DemandeExamenResponseDTO> saisirResultatExamen(
            @PathVariable Long id,
            @RequestParam("compteRendu") String compteRendu,
            @RequestParam("valeursAnalyse") String valeursAnalyse,
            @RequestParam(value = "fichierJointUrl", required = false) String fichierJointUrl,
            @RequestPart(value = "file", required = false) MultipartFile file,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        ResultatExamenRequestDTO dto = new ResultatExamenRequestDTO(compteRendu, valeursAnalyse, fichierJointUrl);
        return ResponseEntity.ok(examenService.saisirResultatExamen(id, dto, file, medecinId));
    }

    @Operation(summary = "Valider le résultat d'un examen pour le rendre visible au patient (M6.5 / RG20)")
    @PreAuthorize("hasRole('MEDECIN')")
    @PatchMapping("/{id}/resultat/valider")
    public ResponseEntity<DemandeExamenResponseDTO> validerResultatExamen(
            @PathVariable Long id,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.validerResultatExamen(id, medecinId));
    }

    @Operation(summary = "Consulter le détail d'une demande d'examen (Médecin, RG11)")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/{id}")
    public ResponseEntity<DemandeExamenResponseDTO> consulterDemandeExamenMedecin(
            @PathVariable Long id,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.consulterDemandeExamenMedecin(id, medecinId));
    }

    @Operation(summary = "Lister les demandes d'examens d'une consultation (Médecin, RG11)")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/consultation/{consultationId}")
    public ResponseEntity<List<DemandeExamenResponseDTO>> listerDemandesParConsultation(
            @PathVariable Long consultationId,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.listerDemandesParConsultation(consultationId, medecinId));
    }

    @Operation(summary = "Lister les demandes d'examens d'un patient (Médecin, RG11)")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<List<DemandeExamenResponseDTO>> listerDemandesParPatient(
            @PathVariable Long patientId,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.listerDemandesParPatient(patientId, medecinId));
    }

    @Operation(summary = "Lister les demandes d'examens du médecin connecté avec filtre optionnel par statut (M8.2.3)")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/medecin")
    public ResponseEntity<List<DemandeExamenResponseDTO>> listerDemandesDuMedecin(
            @RequestParam(required = false) StatutExamen statut,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        return ResponseEntity.ok(examenService.listerDemandesDuMedecin(medecinId, statut));
    }

    @Operation(summary = "Télécharger le bon de demande d'examens (statut EN_ATTENTE) d'une consultation au format PDF (Médecin)")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/consultation/{consultationId}/pdf")
    public ResponseEntity<byte[]> telechargerBonExamensPdf(
            @PathVariable Long consultationId,
            Authentication authentication) {
        Long medecinId = getId(authentication);
        byte[] pdfBytes = examenService.telechargerBonExamensPdf(consultationId, medecinId);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("inline", "bon_examens_consultation_" + consultationId + ".pdf");
        headers.setContentLength(pdfBytes.length);

        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }

    // ================================================================
    // Actions PATIENT
    // ================================================================

    @Operation(summary = "Lister mes demandes d'examens (Patient connecté)")
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/mes-examens")
    public ResponseEntity<List<DemandeExamenResponseDTO>> listerMesExamens(
            Authentication authentication) {
        Long patientId = getId(authentication);
        return ResponseEntity.ok(examenService.listerMesExamens(patientId));
    }

    @Operation(summary = "Lister mes résultats d'examens validés et disponibles (Patient connecté, M6.6 / M8.1.4 / RG20)")
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/mes-resultats")
    public ResponseEntity<List<DemandeExamenResponseDTO>> listerMesResultatsDisponibles(
            Authentication authentication) {
        Long patientId = getId(authentication);
        return ResponseEntity.ok(examenService.listerMesResultatsDisponibles(patientId));
    }

    @Operation(summary = "Consulter le détail d'un de mes examens (Patient connecté, RG20)")
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/mes-examens/{id}")
    public ResponseEntity<DemandeExamenResponseDTO> consulterMonExamen(
            @PathVariable Long id,
            Authentication authentication) {
        Long patientId = getId(authentication);
        return ResponseEntity.ok(examenService.consulterMonExamen(id, patientId));
    }

    // ================================================================
    // Téléchargement fichier joint résultat (Médecin & Patient autorisés)
    // ================================================================

    @Operation(summary = "Télécharger le fichier joint d'un résultat d'examen (Médecin RG11 / Patient RG20)")
    @PreAuthorize("hasAnyRole('MEDECIN', 'PATIENT')")
    @GetMapping({"/{id}/resultat/fichier", "/{id}/resultat/fichier/{fileName}"})
    public ResponseEntity<byte[]> telechargerFichierResultat(
            @PathVariable Long id,
            @PathVariable(required = false) String fileName,
            Authentication authentication) {
        Long userId = getId(authentication);
        boolean isMedecin = isMedecin(authentication);

        FichierResultatDTO fichier = examenService.telechargerFichierResultat(id, userId, isMedecin);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(fichier.getContentType()));
        headers.setContentDispositionFormData("inline", fichier.getNomFichier());
        headers.setContentLength(fichier.getContenu().length);

        return new ResponseEntity<>(fichier.getContenu(), headers, HttpStatus.OK);
    }

    // ================================================================
    // Helpers
    // ================================================================

    private Long getId(Authentication auth) {
        CustomUserDetails userDetails = (CustomUserDetails) auth.getPrincipal();
        return userDetails.getUtilisateur().getId();
    }

    private boolean isMedecin(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_MEDECIN"));
    }
}
