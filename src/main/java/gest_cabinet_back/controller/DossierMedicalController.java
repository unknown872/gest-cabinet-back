package gest_cabinet_back.controller;

import gest_cabinet_back.dto.DocumentMedicalResponseDTO;
import gest_cabinet_back.dto.DossierMedicalRequestDTO;
import gest_cabinet_back.dto.DossierMedicalResponseDTO;
import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.model.TypeDocument;
import gest_cabinet_back.security.CustomUserDetails;
import gest_cabinet_back.service.DossierMedicalService;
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
@RequestMapping("/api/dossiers-medicaux")
@RequiredArgsConstructor
@Tag(name = "Dossiers médicaux", description = "Dossiers et documents médicaux des patients")
public class DossierMedicalController {

    private final DossierMedicalService dossierMedicalService;

    @Operation(summary = "Consulter son dossier médical")
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/mon-dossier")
    public ResponseEntity<DossierMedicalResponseDTO> consulterMonDossier(Authentication authentication) {
        return ResponseEntity.ok(dossierMedicalService.consulterMonDossier(getId(authentication)));
    }

    @Operation(summary = "Consulter le dossier d'un patient pris en charge")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<DossierMedicalResponseDTO> consulterDossierPatient(
            @PathVariable Long patientId, Authentication authentication) {
        return ResponseEntity.ok(
                dossierMedicalService.consulterDossierPatient(patientId, getId(authentication)));
    }

    @Operation(summary = "Mettre à jour les informations médicales d'un patient pris en charge")
    @PreAuthorize("hasRole('MEDECIN')")
    @PutMapping("/patient/{patientId}")
    public ResponseEntity<DossierMedicalResponseDTO> modifierDossierPatient(
            @PathVariable Long patientId,
            @Valid @RequestBody DossierMedicalRequestDTO dto,
            Authentication authentication) {
        return ResponseEntity.ok(
                dossierMedicalService.modifierDossierPatient(patientId, dto, getId(authentication)));
    }

    @Operation(summary = "Lister les documents de son dossier médical")
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/mon-dossier/documents")
    public ResponseEntity<List<DocumentMedicalResponseDTO>> listerMesDocuments(
            Authentication authentication) {
        return ResponseEntity.ok(dossierMedicalService.listerMesDocuments(getId(authentication)));
    }

    @Operation(summary = "Lister les documents du dossier d'un patient pris en charge")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/patient/{patientId}/documents")
    public ResponseEntity<List<DocumentMedicalResponseDTO>> listerDocumentsPatient(
            @PathVariable Long patientId, Authentication authentication) {
        return ResponseEntity.ok(
                dossierMedicalService.listerDocumentsPatient(patientId, getId(authentication)));
    }

    @Operation(summary = "Ajouter un document au dossier d'un patient pris en charge")
    @PreAuthorize("hasRole('MEDECIN')")
    @PostMapping(value = "/patient/{patientId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentMedicalResponseDTO> ajouterDocumentPatient(
            @PathVariable Long patientId,
            @RequestParam String titre,
            @RequestParam TypeDocument typeDocument,
            @RequestParam(required = false) String description,
            @RequestPart("file") MultipartFile fichier,
            Authentication authentication) {
        DocumentMedicalResponseDTO document = dossierMedicalService.ajouterDocumentPatient(
                patientId, titre, typeDocument, description, fichier, getId(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(document);
    }

    @Operation(summary = "Télécharger un document médical autorisé")
    @PreAuthorize("hasAnyRole('MEDECIN', 'PATIENT')")
    @GetMapping("/documents/{documentId}/fichier")
    public ResponseEntity<byte[]> telechargerDocument(
            @PathVariable Long documentId, Authentication authentication) {
        FichierResultatDTO fichier = dossierMedicalService.telechargerDocument(
                documentId, getId(authentication), isMedecin(authentication));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(fichier.getContentType()));
        headers.setContentDispositionFormData("attachment", fichier.getNomFichier());
        headers.setContentLength(fichier.getContenu().length);
        return new ResponseEntity<>(fichier.getContenu(), headers, HttpStatus.OK);
    }

    @Operation(summary = "Supprimer un document du dossier d'un patient pris en charge")
    @PreAuthorize("hasRole('MEDECIN')")
    @DeleteMapping("/patient/{patientId}/documents/{documentId}")
    public ResponseEntity<Void> supprimerDocumentPatient(
            @PathVariable Long patientId,
            @PathVariable Long documentId,
            Authentication authentication) {
        dossierMedicalService.supprimerDocumentPatient(patientId, documentId, getId(authentication));
        return ResponseEntity.noContent().build();
    }

    private Long getId(Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        return userDetails.getUtilisateur().getId();
    }

    private boolean isMedecin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_MEDECIN"));
    }
}
