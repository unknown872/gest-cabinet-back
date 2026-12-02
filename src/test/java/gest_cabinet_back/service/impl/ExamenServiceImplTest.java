package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.DemandeExamenRequestDTO;
import gest_cabinet_back.dto.DemandeExamenResponseDTO;
import gest_cabinet_back.dto.FichierResultatDTO;
import gest_cabinet_back.dto.ResultatExamenRequestDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.DemandeExamen;
import gest_cabinet_back.model.DossierMedical;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.RendezVous;
import gest_cabinet_back.model.ResultatExamen;
import gest_cabinet_back.model.StatutConsultation;
import gest_cabinet_back.model.StatutExamen;
import gest_cabinet_back.model.StatutRdv;
import gest_cabinet_back.repository.ConsultationRepository;
import gest_cabinet_back.repository.DemandeExamenRepository;
import gest_cabinet_back.repository.PatientRepository;
import gest_cabinet_back.repository.RendezVousRepository;
import gest_cabinet_back.repository.ResultatExamenRepository;
import gest_cabinet_back.service.ExamenPdfService;
import gest_cabinet_back.service.FichierStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamenServiceImplTest {

    @Mock
    private DemandeExamenRepository demandeExamenRepository;
    @Mock
    private ResultatExamenRepository resultatExamenRepository;
    @Mock
    private ConsultationRepository consultationRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private RendezVousRepository rendezVousRepository;
    @Mock
    private ExamenPdfService examenPdfService;
    @Mock
    private FichierStorageService fichierStorageService;

    @InjectMocks
    private ExamenServiceImpl examenService;

    private Medecin medecin;
    private Patient patient;
    private RendezVous rdv;
    private DossierMedical dossier;
    private Consultation consultation;
    private DemandeExamen demande;

    @BeforeEach
    void setUp() {
        medecin = new Medecin();
        medecin.setId(10L);
        medecin.setNom("Diallo");
        medecin.setPrenom("Moussa");

        patient = new Patient();
        patient.setId(20L);
        patient.setNom("Ndiaye");
        patient.setPrenom("Awa");

        dossier = new DossierMedical();
        dossier.setId(30L);
        dossier.setNumeroDossier("DM-2026-001");
        dossier.setPatient(patient);

        rdv = new RendezVous();
        rdv.setId(100L);
        rdv.setMedecin(medecin);
        rdv.setPatient(patient);
        rdv.setStatut(StatutRdv.CONFIRME);

        consultation = new Consultation();
        consultation.setId(200L);
        consultation.setRendezVous(rdv);
        consultation.setDossierMedical(dossier);
        consultation.setStatut(StatutConsultation.EN_COURS);

        demande = new DemandeExamen();
        demande.setId(300L);
        demande.setTypeExamen("Bilan sanguin complet");
        demande.setConsignes("À jeun le matin");
        demande.setDateDemande(LocalDateTime.now());
        demande.setStatut(StatutExamen.EN_ATTENTE);
        demande.setConsultation(consultation);
    }

    @Test
    @DisplayName("Créer une demande d'examen avec succès depuis une consultation EN_COURS (M6.1)")
    void creerDemandeExamen_Succes() {
        when(consultationRepository.findById(200L)).thenReturn(Optional.of(consultation));
        when(demandeExamenRepository.save(any(DemandeExamen.class))).thenAnswer(inv -> {
            DemandeExamen d = inv.getArgument(0);
            d.setId(300L);
            return d;
        });

        DemandeExamenRequestDTO dto = new DemandeExamenRequestDTO("Bilan sanguin complet", "À jeun");
        DemandeExamenResponseDTO response = examenService.creerDemandeExamen(200L, dto, 10L);

        assertNotNull(response);
        assertEquals(300L, response.getId());
        assertEquals(StatutExamen.EN_ATTENTE, response.getStatut());
        assertEquals("Bilan sanguin complet", response.getTypeExamen());
        assertEquals(20L, response.getPatientId());
        assertEquals(10L, response.getMedecinId());
    }

    @Test
    @DisplayName("Refuser création si le médecin n'est pas l'auteur de la consultation (RG16)")
    void creerDemandeExamen_AccesRefuseAutreMedecin() {
        when(consultationRepository.findById(200L)).thenReturn(Optional.of(consultation));
        DemandeExamenRequestDTO dto = new DemandeExamenRequestDTO("IRM cérébrale", null);

        assertThrows(AccessDeniedException.class,
                () -> examenService.creerDemandeExamen(200L, dto, 999L));
    }

    @Test
    @DisplayName("Refuser création si la consultation n'est pas EN_COURS")
    void creerDemandeExamen_ConsultationTerminee() {
        consultation.setStatut(StatutConsultation.TERMINEE);
        when(consultationRepository.findById(200L)).thenReturn(Optional.of(consultation));
        DemandeExamenRequestDTO dto = new DemandeExamenRequestDTO("Radio thorax", null);

        assertThrows(ConflictException.class,
                () -> examenService.creerDemandeExamen(200L, dto, 10L));
    }

    @Test
    @DisplayName("Refuser création si le type d'examen est vide")
    void creerDemandeExamen_TypeInvalide() {
        DemandeExamenRequestDTO dto = new DemandeExamenRequestDTO("   ", null);

        assertThrows(BadRequestException.class,
                () -> examenService.creerDemandeExamen(200L, dto, 10L));
    }

    @Test
    @DisplayName("Transition de statut valide EN_ATTENTE -> EN_COURS (RG19)")
    void changerStatutExamen_Succes() {
        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));
        when(demandeExamenRepository.save(any(DemandeExamen.class))).thenAnswer(inv -> inv.getArgument(0));

        DemandeExamenResponseDTO response = examenService.changerStatutExamen(300L, StatutExamen.EN_COURS, 10L);

        assertEquals(StatutExamen.EN_COURS, response.getStatut());
    }

    @Test
    @DisplayName("Refuser transition invalide EN_ATTENTE -> TERMINE sans résultat ou ANNULE -> EN_COURS (RG19)")
    void changerStatutExamen_TransitionInvalide() {
        demande.setStatut(StatutExamen.ANNULE);
        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));

        assertThrows(ConflictException.class,
                () -> examenService.changerStatutExamen(300L, StatutExamen.EN_COURS, 10L));
    }

    @Test
    @DisplayName("Saisir résultat d'examen passe la demande à TERMINE avec valide=false (M6.4)")
    void saisirResultatExamen_Succes() {
        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));
        when(resultatExamenRepository.save(any(ResultatExamen.class))).thenAnswer(inv -> {
            ResultatExamen r = inv.getArgument(0);
            r.setId(400L);
            return r;
        });
        when(demandeExamenRepository.save(any(DemandeExamen.class))).thenAnswer(inv -> inv.getArgument(0));

        ResultatExamenRequestDTO dto = new ResultatExamenRequestDTO(
                "Hémogramme normal", "GB: 6.5, Hb: 13.8", "/files/res-300.pdf");

        DemandeExamenResponseDTO response = examenService.saisirResultatExamen(300L, dto, null, 10L);

        assertEquals(StatutExamen.TERMINE, response.getStatut());
        assertNotNull(response.getResultat());
        assertFalse(response.getResultat().isValide());
        assertEquals("Hémogramme normal", response.getResultat().getCompteRendu());
    }

    @Test
    @DisplayName("Valider résultat d'examen par le médecin prescripteur (M6.5 / RG20)")
    void validerResultatExamen_Succes() {
        ResultatExamen res = new ResultatExamen();
        res.setId(400L);
        res.setCompteRendu("RAS");
        res.setValeursAnalyse("Normales");
        res.setValide(false);
        demande.attacherResultat(res);

        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));
        when(resultatExamenRepository.save(any(ResultatExamen.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeExamenRepository.save(any(DemandeExamen.class))).thenAnswer(inv -> inv.getArgument(0));

        DemandeExamenResponseDTO response = examenService.validerResultatExamen(300L, 10L);

        assertEquals(StatutExamen.TERMINE, response.getStatut());
        assertNotNull(response.getResultat());
        assertTrue(response.getResultat().isValide());
        assertNotNull(response.getResultat().getDateValidation());
    }

    @Test
    @DisplayName("Refuser validation si aucun résultat n'a été saisi")
    void validerResultatExamen_SansResultat() {
        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));

        assertThrows(ConflictException.class,
                () -> examenService.validerResultatExamen(300L, 10L));
    }

    @Test
    @DisplayName("Patient ne voit pas un résultat non validé (RG20)")
    void consulterMonExamen_MasqueResultatNonValide() {
        ResultatExamen res = new ResultatExamen();
        res.setId(400L);
        res.setCompteRendu("Confidentiel avant validation");
        res.setValeursAnalyse("...");
        res.setValide(false);
        demande.attacherResultat(res);
        demande.setStatut(StatutExamen.TERMINE);

        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));

        DemandeExamenResponseDTO response = examenService.consulterMonExamen(300L, 20L);

        assertEquals(StatutExamen.TERMINE, response.getStatut());
        assertNull(response.getResultat());
    }

    @Test
    @DisplayName("Patient voit le résultat une fois validé par le médecin (RG20)")
    void consulterMonExamen_AfficheResultatValide() {
        ResultatExamen res = new ResultatExamen();
        res.setId(400L);
        res.setCompteRendu("Résultat validé");
        res.setValeursAnalyse("Normales");
        res.setValide(true);
        res.setDateValidation(LocalDateTime.now());
        demande.attacherResultat(res);
        demande.setStatut(StatutExamen.TERMINE);

        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));

        DemandeExamenResponseDTO response = examenService.consulterMonExamen(300L, 20L);

        assertNotNull(response.getResultat());
        assertTrue(response.getResultat().isValide());
        assertEquals("Résultat validé", response.getResultat().getCompteRendu());
    }

    @Test
    @DisplayName("Refuser accès patient à l'examen d'un autre patient")
    void consulterMonExamen_AccesRefuseAutrePatient() {
        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));

        assertThrows(AccessDeniedException.class,
                () -> examenService.consulterMonExamen(300L, 999L));
    }

    @Test
    @DisplayName("Médecin sans relation de prise en charge ne peut pas consulter les examens du patient (RG11)")
    void listerDemandesParPatient_SansPriseEnCharge() {
        when(patientRepository.existsById(20L)).thenReturn(true);
        when(rendezVousRepository.existsByPatientIdAndMedecinId(20L, 999L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> examenService.listerDemandesParPatient(20L, 999L));
    }

    @Test
    @DisplayName("Lister les résultats disponibles d'un patient (M6.6 / M8.1.4)")
    void listerMesResultatsDisponibles_Succes() {
        ResultatExamen res = new ResultatExamen();
        res.setId(400L);
        res.setCompteRendu("OK");
        res.setValeursAnalyse("Normales");
        res.setValide(true);
        demande.attacherResultat(res);

        when(demandeExamenRepository.findResultatsValidesByPatientId(20L)).thenReturn(List.of(demande));

        List<DemandeExamenResponseDTO> list = examenService.listerMesResultatsDisponibles(20L);

        assertEquals(1, list.size());
        assertNotNull(list.get(0).getResultat());
    }

    @Test
    @DisplayName("Demande introuvable lève RessourceNotFoundException")
    void consulterDemandeExamen_Introuvable() {
        when(demandeExamenRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RessourceNotFoundException.class,
                () -> examenService.consulterDemandeExamenMedecin(999L, 10L));
    }

    @Test
    @DisplayName("Télécharger le bon d'examens PDF (statut EN_ATTENTE uniquement) avec succès")
    void telechargerBonExamensPdf_Succes() {
        byte[] expectedPdf = "%PDF-1.4".getBytes();
        when(consultationRepository.findById(200L)).thenReturn(Optional.of(consultation));
        when(rendezVousRepository.existsByPatientIdAndMedecinId(20L, 10L)).thenReturn(true);
        when(demandeExamenRepository.findByConsultationIdAndStatutOrderByDateDemandeDesc(
                200L, StatutExamen.EN_ATTENTE)).thenReturn(List.of(demande));
        when(examenPdfService.genererBonExamensPdf(consultation, List.of(demande))).thenReturn(expectedPdf);

        byte[] result = examenService.telechargerBonExamensPdf(200L, 10L);

        assertArrayEquals(expectedPdf, result);
        verify(examenPdfService).genererBonExamensPdf(consultation, List.of(demande));
    }

    @Test
    @DisplayName("Refuser téléchargement du bon d'examens PDF si aucun examen EN_ATTENTE")
    void telechargerBonExamensPdf_AucunExamenEnAttente() {
        when(consultationRepository.findById(200L)).thenReturn(Optional.of(consultation));
        when(rendezVousRepository.existsByPatientIdAndMedecinId(20L, 10L)).thenReturn(true);
        when(demandeExamenRepository.findByConsultationIdAndStatutOrderByDateDemandeDesc(
                200L, StatutExamen.EN_ATTENTE)).thenReturn(List.of());

        assertThrows(ConflictException.class,
                () -> examenService.telechargerBonExamensPdf(200L, 10L));
        verifyNoInteractions(examenPdfService);
    }

    @Test
    @DisplayName("Refuser téléchargement du bon d'examens PDF sans prise en charge (RG11)")
    void telechargerBonExamensPdf_SansPriseEnCharge() {
        when(consultationRepository.findById(200L)).thenReturn(Optional.of(consultation));
        when(rendezVousRepository.existsByPatientIdAndMedecinId(20L, 999L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> examenService.telechargerBonExamensPdf(200L, 999L));
        verifyNoInteractions(examenPdfService);
    }

    @Test
    @DisplayName("Saisir résultat avec fichier joint renseigne automatiquement fichierJointUrl (M6.4)")
    void saisirResultatExamen_AvecFichierJoint_Succes() {
        ResultatExamen ancienRes = new ResultatExamen();
        ancienRes.setId(400L);
        ancienRes.setCompteRendu("Ancien");
        ancienRes.setValeursAnalyse("Anciennes");
        ancienRes.setValide(false);
        ancienRes.setFichierJointUrl("/api/examens/300/resultat/fichier/ancien.pdf");
        demande.attacherResultat(ancienRes);

        MockMultipartFile file = new MockMultipartFile(
                "file", "compte_rendu.pdf", "application/pdf", "pdf-bytes".getBytes());

        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));
        when(fichierStorageService.stockerFichierResultatExamen(300L, file)).thenReturn("resultat_300_uuid.pdf");
        when(resultatExamenRepository.save(any(ResultatExamen.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeExamenRepository.save(any(DemandeExamen.class))).thenAnswer(inv -> inv.getArgument(0));

        ResultatExamenRequestDTO dto = new ResultatExamenRequestDTO(
                "Hémogramme normal", "GB: 6.5, Hb: 13.8", null);
        DemandeExamenResponseDTO response = examenService.saisirResultatExamen(300L, dto, file, 10L);

        assertEquals(StatutExamen.TERMINE, response.getStatut());
        assertNotNull(response.getResultat());
        assertEquals("/api/examens/300/resultat/fichier/resultat_300_uuid.pdf",
                response.getResultat().getFichierJointUrl());
        verify(fichierStorageService).supprimerFichierSiPresent("ancien.pdf");
    }

    @Test
    @DisplayName("Refuser saisie avec fichier si le résultat est déjà validé (RG20)")
    void saisirResultatExamen_ResultatDejaValide() {
        ResultatExamen res = new ResultatExamen();
        res.setId(400L);
        res.setValide(true);
        demande.attacherResultat(res);

        MockMultipartFile file = new MockMultipartFile(
                "file", "compte_rendu.pdf", "application/pdf", "pdf-bytes".getBytes());
        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));

        ResultatExamenRequestDTO dto = new ResultatExamenRequestDTO("RAS", "Normales", null);
        assertThrows(ConflictException.class,
                () -> examenService.saisirResultatExamen(300L, dto, file, 10L));
        verifyNoInteractions(fichierStorageService);
    }

    @Test
    @DisplayName("Patient ne peut pas télécharger le fichier d'un résultat non validé (RG20)")
    void telechargerFichierResultat_PatientResultatNonValide() {
        ResultatExamen res = new ResultatExamen();
        res.setId(400L);
        res.setValide(false);
        res.setFichierJointUrl("/api/examens/300/resultat/fichier/resultat_300_uuid.pdf");
        demande.attacherResultat(res);

        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));

        assertThrows(ConflictException.class,
                () -> examenService.telechargerFichierResultat(300L, 20L, false));
        verifyNoInteractions(fichierStorageService);
    }

    @Test
    @DisplayName("Patient télécharge le fichier d'un résultat validé avec succès (RG20)")
    void telechargerFichierResultat_PatientValideSucces() {
        ResultatExamen res = new ResultatExamen();
        res.setId(400L);
        res.setValide(true);
        res.setFichierJointUrl("/api/examens/300/resultat/fichier/resultat_300_uuid.pdf");
        demande.attacherResultat(res);

        byte[] bytes = "pdf-bytes".getBytes();
        when(demandeExamenRepository.findById(300L)).thenReturn(Optional.of(demande));
        when(fichierStorageService.lireFichierResultatExamen("resultat_300_uuid.pdf")).thenReturn(bytes);
        when(fichierStorageService.determinerContentType("resultat_300_uuid.pdf")).thenReturn("application/pdf");

        FichierResultatDTO dto = examenService.telechargerFichierResultat(300L, 20L, false);

        assertArrayEquals(bytes, dto.getContenu());
        assertEquals("resultat_300_uuid.pdf", dto.getNomFichier());
        assertEquals("application/pdf", dto.getContentType());
    }
}
