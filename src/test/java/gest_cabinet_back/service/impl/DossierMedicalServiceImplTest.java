package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.model.DocumentMedical;
import gest_cabinet_back.model.DossierMedical;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.repository.DocumentMedicalRepository;
import gest_cabinet_back.repository.DossierMedicalRepository;
import gest_cabinet_back.repository.PatientRepository;
import gest_cabinet_back.repository.RendezVousRepository;
import gest_cabinet_back.service.FichierStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DossierMedicalServiceImplTest {

    @Mock
    private DossierMedicalRepository dossierMedicalRepository;
    @Mock
    private DocumentMedicalRepository documentMedicalRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private RendezVousRepository rendezVousRepository;
    @Mock
    private FichierStorageService fichierStorageService;

    @InjectMocks
    private DossierMedicalServiceImpl dossierMedicalService;

    @Test
    void consulterMonDossier_creeUnDossierPourUnPatientExistant() {
        Patient patient = new Patient();
        patient.setId(42L);
        patient.setCodePatient("PAT-000042");
        patient.setNom("Diallo");
        patient.setPrenom("Awa");

        when(patientRepository.findById(42L)).thenReturn(Optional.of(patient));
        when(dossierMedicalRepository.findByPatientId(42L)).thenReturn(Optional.empty());
        when(dossierMedicalRepository.save(any(DossierMedical.class))).thenAnswer(invocation -> {
            DossierMedical dossier = invocation.getArgument(0);
            dossier.setId(5L);
            return dossier;
        });

        var result = dossierMedicalService.consulterMonDossier(42L);

        assertEquals(5L, result.getId());
        assertEquals(42L, result.getPatientId());
        assertEquals("PAT-000042", result.getCodePatient());
        assertTrue(result.getNumeroDossier().startsWith("DM-42-"));
        assertNotNull(result.getDateCreation());
    }

    @Test
    void consulterDossierPatient_refuseUnMedecinSansRelationDePriseEnCharge() {
        when(patientRepository.existsById(42L)).thenReturn(true);
        when(rendezVousRepository.existsByPatientIdAndMedecinId(42L, 7L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> dossierMedicalService.consulterDossierPatient(42L, 7L));
        verifyNoInteractions(dossierMedicalRepository);
    }

    @Test
    void telechargerDocument_refuseUnPatientQuiNestPasProprietaire() {
        Patient patient = new Patient();
        patient.setId(42L);
        DossierMedical dossier = new DossierMedical();
        dossier.setPatient(patient);
        DocumentMedical document = new DocumentMedical();
        document.setDossierMedical(dossier);

        when(documentMedicalRepository.findById(11L)).thenReturn(Optional.of(document));

        assertThrows(AccessDeniedException.class,
                () -> dossierMedicalService.telechargerDocument(11L, 99L, false));
        verifyNoInteractions(fichierStorageService);
    }

    @Test
    void telechargerDocument_retourneLeContenuApresVerificationDuPatient() {
        Patient patient = new Patient();
        patient.setId(42L);
        DossierMedical dossier = new DossierMedical();
        dossier.setPatient(patient);
        DocumentMedical document = new DocumentMedical();
        document.setId(11L);
        document.setCheminFichier("document_test.pdf");
        document.setDossierMedical(dossier);
        byte[] content = {1, 2, 3};

        when(documentMedicalRepository.findById(11L)).thenReturn(Optional.of(document));
        when(fichierStorageService.lireFichierDocumentMedical("document_test.pdf")).thenReturn(content);
        when(fichierStorageService.determinerContentTypeDocumentMedical("document_test.pdf"))
                .thenReturn("application/pdf");

        FichierResultatDTO result = dossierMedicalService.telechargerDocument(11L, 42L, false);

        assertArrayEquals(content, result.getContenu());
        assertEquals("application/pdf", result.getContentType());
        assertEquals("document_medical_11.pdf", result.getNomFichier());
    }
}
