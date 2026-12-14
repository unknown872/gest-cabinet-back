package gest_cabinet_back.controller;

import gest_cabinet_back.dto.ActeMedicalRequestDTO;
import gest_cabinet_back.dto.ActeMedicalResponseDTO;
import gest_cabinet_back.service.ActeMedicalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/actes-medicaux")
@RequiredArgsConstructor
@Tag(name = "Actes Médicaux", description = "Gestion du référentiel des actes médicaux et tarifs (M9.3.2 / RG22)")
public class ActeMedicalController {

    private final ActeMedicalService acteMedicalService;

    @Operation(summary = "Créer un acte médical dans le référentiel (Administrateur)")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @PostMapping
    public ResponseEntity<ActeMedicalResponseDTO> creerActe(@Valid @RequestBody ActeMedicalRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(acteMedicalService.creerActe(dto));
    }

    @Operation(summary = "Modifier un acte médical du référentiel (Administrateur)")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @PutMapping("/{id}")
    public ResponseEntity<ActeMedicalResponseDTO> modifierActe(
            @PathVariable Long id,
            @Valid @RequestBody ActeMedicalRequestDTO dto) {
        return ResponseEntity.ok(acteMedicalService.modifierActe(id, dto));
    }

    @Operation(summary = "Supprimer un acte médical du référentiel (Administrateur)")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerActe(@PathVariable Long id) {
        acteMedicalService.supprimerActe(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Lister tous les actes médicaux (Admin, Médecin, Secrétaire)")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR', 'MEDECIN', 'SECRETAIRE')")
    @GetMapping
    public ResponseEntity<List<ActeMedicalResponseDTO>> listerActes() {
        return ResponseEntity.ok(acteMedicalService.listerActes());
    }

    @Operation(summary = "Consulter un acte médical par son identifiant (Admin, Médecin, Secrétaire)")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR', 'MEDECIN', 'SECRETAIRE')")
    @GetMapping("/{id}")
    public ResponseEntity<ActeMedicalResponseDTO> consulterActe(@PathVariable Long id) {
        return ResponseEntity.ok(acteMedicalService.consulterActe(id));
    }
}
