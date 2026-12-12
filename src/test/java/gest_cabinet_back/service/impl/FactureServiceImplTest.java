package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.FactureCreateRequestDTO;
import gest_cabinet_back.dto.FactureResponseDTO;
import gest_cabinet_back.dto.LigneFactureRequestDTO;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.model.ActeMedical;
import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.DossierMedical;
import gest_cabinet_back.model.Facture;
import gest_cabinet_back.model.LigneFacture;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.RendezVous;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.model.StatutConsultation;
import gest_cabinet_back.model.StatutFacture;
import gest_cabinet_back.repository.ActeMedicalRepository;
import gest_cabinet_back.repository.ConsultationRepository;
import gest_cabinet_back.repository.FactureRepository;
import gest_cabinet_back.repository.RendezVousRepository;
import gest_cabinet_back.service.FacturePdfService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FactureServiceImplTest {

    @Mock
    private FactureRepository factureRepository;
    @Mock
    private ConsultationRepository consultationRepository;
    @Mock
    private ActeMedicalRepository acteMedicalRepository;
    @Mock
    private RendezVousRepository rendezVousRepository;
    @Mock
    private FacturePdfService facturePdfService;

    @InjectMocks
    private FactureServiceImpl factureService;

    private Medecin medecin;
    private Patient patient;
    private Patient autrePatient;
    private Consultation consultation;

    @BeforeEach
    void setUp() {
        medecin = new Medecin();
        medecin.setId(10L);
        medecin.setNom("Diallo");
        medecin.setPrenom("Moussa");
        medecin.setRole(Role.MEDECIN);

        patient = new Patient();
        patient.setId(20L);
        patient.setNom("Ndiaye");
        patient.setPrenom("Awa");
        patient.setRole(Role.PATIENT);

        autrePatient = new Patient();
        autrePatient.setId(99L);
        autrePatient.setRole(Role.PATIENT);

        RendezVous rdv = new RendezVous();
        rdv.setId(100L);
        rdv.setMedecin(medecin);
        rdv.setPatient(patient);

        DossierMedical dossier = new DossierMedical();
        dossier.setId(30L);
        dossier.setNumeroDossier("DM-20-ABC123");
        dossier.setPatient(patient);

        consultation = new Consultation();
        consultation.setId(200L);
        consultation.setDateHeure(LocalDateTime.now());
        consultation.setStatut(StatutConsultation.TERMINEE);
        consultation.setRendezVous(rdv);
        consultation.setDossierMedical(dossier);
    }

    @Test
    void genererFactureAutomatiquePourConsultation_creeFactureAvecTarifDefaut() {
        when(factureRepository.findByConsultationId(200L)).thenReturn(Optional.empty());
        when(acteMedicalRepository.findByCodeIgnoreCase("CONSULTATION")).thenReturn(Optional.empty());
        when(factureRepository.save(any(Facture.class))).thenAnswer(inv -> {
            Facture f = inv.getArgument(0);
            f.setId(1L);
            return f;
        });

        FactureResponseDTO dto = factureService.genererFactureAutomatiquePourConsultation(consultation);

        assertEquals(StatutFacture.NON_PAYEE, dto.getStatut());
        assertEquals(15000.0, dto.getMontantTotal());
        assertEquals(0.0, dto.getMontantRegle());
        assertEquals(15000.0, dto.getResteAPayer());
        assertEquals(1, dto.getLignes().size());
        assertEquals("Consultation médicale", dto.getLignes().get(0).getDesignation());
    }

    @Test
    void genererFacture_consultationNonTerminee_leveConflict() {
        consultation.setStatut(StatutConsultation.EN_COURS);
        when(consultationRepository.findById(200L)).thenReturn(Optional.of(consultation));

        assertThrows(ConflictException.class,
                () -> factureService.genererFacture(new FactureCreateRequestDTO(200L, List.of())));
    }

    @Test
    void ajouterLigne_factureNonPayee_recalculeTotal() {
        Facture facture = new Facture();
        facture.setId(1L);
        facture.setNumeroFacture("FAC-20261209-ABC123");
        facture.setStatut(StatutFacture.NON_PAYEE);
        facture.setMontantTotal(15000.0);
        facture.setMontantRegle(0.0);
        facture.setConsultation(consultation);

        LigneFacture ligneBase = new LigneFacture();
        ligneBase.setId(10L);
        ligneBase.setDesignation("Consultation médicale");
        ligneBase.setQuantite(1);
        ligneBase.setPrixUnitaire(15000.0);
        ligneBase.setTotalLigne(15000.0);
        ligneBase.setFacture(facture);
        facture.getLignes().add(ligneBase);

        ActeMedical ecg = new ActeMedical();
        ecg.setId(5L);
        ecg.setCode("ECG");
        ecg.setLibelle("Électrocardiogramme");
        ecg.setTarifBase(10000.0);

        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));
        when(acteMedicalRepository.findById(5L)).thenReturn(Optional.of(ecg));
        when(factureRepository.save(any(Facture.class))).thenAnswer(inv -> inv.getArgument(0));

        FactureResponseDTO dto = factureService.ajouterLigne(
                1L, new LigneFactureRequestDTO(5L, null, 2, null));

        assertEquals(35000.0, dto.getMontantTotal());
        assertEquals(2, dto.getLignes().size());
    }

    @Test
    void annulerFacture_dejaPayee_leveConflict() {
        Facture facture = new Facture();
        facture.setId(1L);
        facture.setStatut(StatutFacture.PAYEE);
        facture.setMontantRegle(15000.0);

        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));

        assertThrows(ConflictException.class, () -> factureService.annulerFacture(1L));
    }

    @Test
    void consulterFacture_autrePatient_leveAccessDenied() {
        Facture facture = new Facture();
        facture.setId(1L);
        facture.setConsultation(consultation);

        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));

        assertThrows(AccessDeniedException.class,
                () -> factureService.consulterFacture(1L, autrePatient));
    }
}
