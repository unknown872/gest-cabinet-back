package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.ReglementRequestDTO;
import gest_cabinet_back.dto.ReglementResponseDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.model.Facture;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.ModePaiement;
import gest_cabinet_back.model.Reglement;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.model.StatutFacture;
import gest_cabinet_back.repository.FactureRepository;
import gest_cabinet_back.repository.ReglementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReglementServiceImplTest {

    @Mock
    private ReglementRepository reglementRepository;
    @Mock
    private FactureRepository factureRepository;

    @InjectMocks
    private ReglementServiceImpl reglementService;

    private Facture facture;

    @BeforeEach
    void setUp() {
        facture = new Facture();
        facture.setId(1L);
        facture.setNumeroFacture("FAC-20261209-001");
        facture.setMontantTotal(20000.0);
        facture.setMontantRegle(0.0);
        facture.setStatut(StatutFacture.NON_PAYEE);
    }

    @Test
    void enregistrerReglement_paiementPartielPuisSolde_metAJourStatut() {
        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));
        when(reglementRepository.save(any(Reglement.class))).thenAnswer(inv -> {
            Reglement r = inv.getArgument(0);
            r.setId(10L);
            return r;
        });

        // 1er règlement partiel de 8000
        ReglementResponseDTO r1 = reglementService.enregistrerReglement(
                1L, new ReglementRequestDTO(8000.0, ModePaiement.ESPECES, "REC-01"));

        assertEquals(8000.0, r1.getMontant());
        assertEquals(StatutFacture.PARTIELLEMENT_PAYEE, facture.getStatut());
        assertEquals(8000.0, facture.getMontantRegle());

        // 2e règlement pour solder (12000)
        ReglementResponseDTO r2 = reglementService.enregistrerReglement(
                1L, new ReglementRequestDTO(12000.0, ModePaiement.CARTE_BANCAIRE, "CB-99"));

        assertEquals(12000.0, r2.getMontant());
        assertEquals(StatutFacture.PAYEE, facture.getStatut());
        assertEquals(20000.0, facture.getMontantRegle());
    }

    @Test
    void enregistrerReglement_montantSuperieurResteAPayer_leveBadRequest() {
        facture.setMontantRegle(15000.0);
        facture.setStatut(StatutFacture.PARTIELLEMENT_PAYEE);
        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));

        assertThrows(BadRequestException.class, () ->
                reglementService.enregistrerReglement(
                        1L, new ReglementRequestDTO(6000.0, ModePaiement.ESPECES, null)));
        verify(reglementRepository, never()).save(any());
    }

    @Test
    void enregistrerReglement_factureAnnulee_leveConflict() {
        facture.setStatut(StatutFacture.ANNULEE);
        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));

        assertThrows(ConflictException.class, () ->
                reglementService.enregistrerReglement(
                        1L, new ReglementRequestDTO(5000.0, ModePaiement.ESPECES, null)));
    }

    @Test
    void listerReglementsParFacture_medecin_leveAccessDenied() {
        Medecin medecin = new Medecin();
        medecin.setId(5L);
        medecin.setRole(Role.MEDECIN);

        assertThrows(AccessDeniedException.class,
                () -> reglementService.listerReglementsParFacture(1L, medecin));
    }
}
