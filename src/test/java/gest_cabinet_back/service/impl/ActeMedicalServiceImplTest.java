package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.ActeMedicalRequestDTO;
import gest_cabinet_back.dto.ActeMedicalResponseDTO;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.model.ActeMedical;
import gest_cabinet_back.repository.ActeMedicalRepository;
import gest_cabinet_back.repository.LigneFactureRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActeMedicalServiceImplTest {

    @Mock
    private ActeMedicalRepository acteMedicalRepository;

    @Mock
    private LigneFactureRepository ligneFactureRepository;

    @InjectMocks
    private ActeMedicalServiceImpl acteMedicalService;

    @Test
    void creerActe_succes_normaliseCode() {
        ActeMedicalRequestDTO dto = new ActeMedicalRequestDTO(
                "cons_gen", "Consultation générale", "Consultation standard", 15000.0, true);

        when(acteMedicalRepository.existsByCodeIgnoreCase("CONS_GEN")).thenReturn(false);
        when(acteMedicalRepository.save(any(ActeMedical.class))).thenAnswer(inv -> {
            ActeMedical a = inv.getArgument(0);
            a.setId(1L);
            return a;
        });

        ActeMedicalResponseDTO res = acteMedicalService.creerActe(dto);

        assertEquals(1L, res.getId());
        assertEquals("CONS_GEN", res.getCode());
        assertEquals(15000.0, res.getTarifBase());
    }

    @Test
    void creerActe_codeExistant_leveConflict() {
        ActeMedicalRequestDTO dto = new ActeMedicalRequestDTO(
                "CONSULTATION", "Consultation", null, 15000.0, true);
        when(acteMedicalRepository.existsByCodeIgnoreCase("CONSULTATION")).thenReturn(true);

        assertThrows(ConflictException.class, () -> acteMedicalService.creerActe(dto));
        verify(acteMedicalRepository, never()).save(any());
    }

    @Test
    void supprimerActe_utiliseDansFacture_leveConflict() {
        ActeMedical acte = new ActeMedical();
        acte.setId(5L);
        when(acteMedicalRepository.findById(5L)).thenReturn(Optional.of(acte));
        when(ligneFactureRepository.existsByActeMedicalId(5L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> acteMedicalService.supprimerActe(5L));
        verify(acteMedicalRepository, never()).delete(any());
    }
}
