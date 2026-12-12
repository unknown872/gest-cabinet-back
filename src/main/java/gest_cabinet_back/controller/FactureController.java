package gest_cabinet_back.controller;

import gest_cabinet_back.dto.FactureCreateRequestDTO;
import gest_cabinet_back.dto.FactureResponseDTO;
import gest_cabinet_back.dto.LigneFactureRequestDTO;
import gest_cabinet_back.model.StatutFacture;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.security.CustomUserDetails;
import gest_cabinet_back.service.FactureService;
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

import java.util.List;

@RestController
@RequestMapping("/api/factures")
@RequiredArgsConstructor
@Tag(name = "Factures", description = "Gestion de la facturation des consultations (Module M7)")
public class FactureController {

    private final FactureService factureService;

    // ================================================================
    // Actions SECRETAIRE
    // ================================================================

    @Operation(summary = "Générer une facture pour une consultation terminée (M7.1 / RG21)")
    @PreAuthorize("hasRole('SECRETAIRE')")
    @PostMapping
    public ResponseEntity<FactureResponseDTO> genererFacture(
            @Valid @RequestBody FactureCreateRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(factureService.genererFacture(dto));
    }

    @Operation(summary = "Ajouter une ligne d'acte ou de prestation à une facture non payée (M7.2, M7.3)")
    @PreAuthorize("hasRole('SECRETAIRE')")
    @PostMapping("/{id}/lignes")
    public ResponseEntity<FactureResponseDTO> ajouterLigne(
            @PathVariable Long id,
            @Valid @RequestBody LigneFactureRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(factureService.ajouterLigne(id, dto));
    }

    @Operation(summary = "Modifier une ligne d'une facture non payée (M7.2, M7.3)")
    @PreAuthorize("hasRole('SECRETAIRE')")
    @PutMapping("/{id}/lignes/{ligneId}")
    public ResponseEntity<FactureResponseDTO> modifierLigne(
            @PathVariable Long id,
            @PathVariable Long ligneId,
            @Valid @RequestBody LigneFactureRequestDTO dto) {
        return ResponseEntity.ok(factureService.modifierLigne(id, ligneId, dto));
    }

    @Operation(summary = "Supprimer une ligne d'une facture non payée")
    @PreAuthorize("hasRole('SECRETAIRE')")
    @DeleteMapping("/{id}/lignes/{ligneId}")
    public ResponseEntity<FactureResponseDTO> supprimerLigne(
            @PathVariable Long id,
            @PathVariable Long ligneId) {
        return ResponseEntity.ok(factureService.supprimerLigne(id, ligneId));
    }

    @Operation(summary = "Annuler une facture sans règlement (RG24)")
    @PreAuthorize("hasRole('SECRETAIRE')")
    @PatchMapping("/{id}/annuler")
    public ResponseEntity<FactureResponseDTO> annulerFacture(@PathVariable Long id) {
        return ResponseEntity.ok(factureService.annulerFacture(id));
    }

    // ================================================================
    // Consultation & Téléchargement PDF (Multi-rôles)
    // ================================================================

    @Operation(summary = "Lister toutes les factures avec filtre optionnel par statut (Secrétaire, Admin) (M7.5)")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR', 'SECRETAIRE')")
    @GetMapping
    public ResponseEntity<List<FactureResponseDTO>> listerFactures(
            @RequestParam(required = false) StatutFacture statut) {
        return ResponseEntity.ok(factureService.listerFactures(statut));
    }

    @Operation(summary = "Lister les factures liées aux consultations du médecin connecté")
    @PreAuthorize("hasRole('MEDECIN')")
    @GetMapping("/medecin")
    public ResponseEntity<List<FactureResponseDTO>> listerFacturesMedecin(
            @RequestParam(required = false) StatutFacture statut,
            Authentication authentication) {
        Long medecinId = getUtilisateur(authentication).getId();
        return ResponseEntity.ok(factureService.listerFacturesMedecin(medecinId, statut));
    }

    @Operation(summary = "Lister les factures du patient connecté (M7.7 / M8.1.5)")
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/mes-factures")
    public ResponseEntity<List<FactureResponseDTO>> listerMesFactures(
            @RequestParam(required = false) StatutFacture statut,
            Authentication authentication) {
        Long patientId = getUtilisateur(authentication).getId();
        return ResponseEntity.ok(factureService.listerMesFactures(patientId, statut));
    }

    @Operation(summary = "Consulter la facture d'une consultation donnée")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR', 'SECRETAIRE', 'MEDECIN', 'PATIENT')")
    @GetMapping("/consultation/{consultationId}")
    public ResponseEntity<FactureResponseDTO> consulterFactureParConsultation(
            @PathVariable Long consultationId,
            Authentication authentication) {
        return ResponseEntity.ok(
                factureService.consulterFactureParConsultation(consultationId, getUtilisateur(authentication)));
    }

    @Operation(summary = "Consulter le détail d'une facture par son identifiant")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR', 'SECRETAIRE', 'MEDECIN', 'PATIENT')")
    @GetMapping("/{id}")
    public ResponseEntity<FactureResponseDTO> consulterFacture(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                factureService.consulterFacture(id, getUtilisateur(authentication)));
    }

    @Operation(summary = "Télécharger la facture au format PDF (M7.6, M7.7)")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR', 'SECRETAIRE', 'MEDECIN', 'PATIENT')")
    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> telechargerFacturePdf(
            @PathVariable Long id,
            Authentication authentication) {
        byte[] pdfBytes = factureService.genererFacturePdf(id, getUtilisateur(authentication));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=facture_" + id + ".pdf");
        headers.setContentLength(pdfBytes.length);

        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }

    private Utilisateur getUtilisateur(Authentication authentication) {
        return ((CustomUserDetails) authentication.getPrincipal()).getUtilisateur();
    }
}
