package gest_cabinet_back.controller;

import gest_cabinet_back.dto.ReglementRequestDTO;
import gest_cabinet_back.dto.ReglementResponseDTO;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.security.CustomUserDetails;
import gest_cabinet_back.service.ReglementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Règlements", description = "Gestion des règlements et paiements partiels ou globaux (Module M7)")
public class ReglementController {

    private final ReglementService reglementService;

    @Operation(summary = "Enregistrer un règlement (partiel ou total) pour une facture (Secrétaire) (M7.4)")
    @PreAuthorize("hasRole('SECRETAIRE')")
    @PostMapping("/factures/{factureId}/reglements")
    public ResponseEntity<ReglementResponseDTO> enregistrerReglement(
            @PathVariable Long factureId,
            @Valid @RequestBody ReglementRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reglementService.enregistrerReglement(factureId, dto));
    }

    @Operation(summary = "Lister les règlements d'une facture (Secrétaire, Admin, Patient propriétaire)")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR', 'SECRETAIRE', 'PATIENT')")
    @GetMapping("/factures/{factureId}/reglements")
    public ResponseEntity<List<ReglementResponseDTO>> listerReglementsParFacture(
            @PathVariable Long factureId,
            Authentication authentication) {
        return ResponseEntity.ok(
                reglementService.listerReglementsParFacture(factureId, getUtilisateur(authentication)));
    }

    @Operation(summary = "Lister l'historique des règlements du patient connecté")
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/reglements/mes-reglements")
    public ResponseEntity<List<ReglementResponseDTO>> listerMesReglements(Authentication authentication) {
        Long patientId = getUtilisateur(authentication).getId();
        return ResponseEntity.ok(reglementService.listerMesReglements(patientId));
    }

    private Utilisateur getUtilisateur(Authentication authentication) {
        return ((CustomUserDetails) authentication.getPrincipal()).getUtilisateur();
    }
}
