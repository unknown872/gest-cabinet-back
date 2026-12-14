package gest_cabinet_back.controller;

import gest_cabinet_back.dto.MedecinResponseDTO;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.service.MedecinService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/medecins")
@RequiredArgsConstructor
public class MedecinController {

    private final MedecinService medecinService;

    @PreAuthorize("hasAnyRole('ADMINISTRATEUR','MEDECIN','SECRETAIRE','PATIENT')")
    @Operation(summary = "Find all medecins")
    @GetMapping
    @Transactional(readOnly = true)
    public List<MedecinResponseDTO> findAll() {
        return medecinService.findAll().stream()
                .map(MedecinResponseDTO::from)
                .collect(Collectors.toList());
    }

    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @Operation(summary = "Save a new medecin")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Medecin save(@RequestBody Medecin medecin) {
        return medecinService.save(medecin);
    }

    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @Operation(summary = "Delete a medecin by id")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        medecinService.delete(id);
        return ResponseEntity.noContent().build();
    }

}
