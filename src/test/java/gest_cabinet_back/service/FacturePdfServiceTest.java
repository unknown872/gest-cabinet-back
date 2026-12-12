package gest_cabinet_back.service;

import gest_cabinet_back.model.ActeMedical;
import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.DossierMedical;
import gest_cabinet_back.model.Facture;
import gest_cabinet_back.model.LigneFacture;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.RendezVous;
import gest_cabinet_back.model.StatutFacture;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class FacturePdfServiceTest {

    private final FacturePdfService facturePdfService = new FacturePdfService();

    @Test
    void genererPdf_contientColonnesEtPrixDesActes() {
        Medecin medecin = new Medecin();
        medecin.setNom("Diallo");
        medecin.setPrenom("Moussa");

        Patient patient = new Patient();
        patient.setNom("Ndiaye");
        patient.setPrenom("Awa");

        RendezVous rdv = new RendezVous();
        rdv.setMedecin(medecin);
        rdv.setPatient(patient);

        DossierMedical dossier = new DossierMedical();
        dossier.setNumeroDossier("DM-20-001");
        dossier.setPatient(patient);

        Consultation consultation = new Consultation();
        consultation.setDateHeure(LocalDateTime.of(2026, 12, 12, 10, 30));
        consultation.setRendezVous(rdv);
        consultation.setDossierMedical(dossier);

        Facture facture = new Facture();
        facture.setNumeroFacture("FAC-20261212-ABC123");
        facture.setDateEmission(LocalDateTime.of(2026, 12, 12, 11, 0));
        facture.setStatut(StatutFacture.NON_PAYEE);
        facture.setMontantTotal(35000.0);
        facture.setMontantRegle(0.0);
        facture.setConsultation(consultation);

        ActeMedical ecg = new ActeMedical();
        ecg.setCode("ECG");
        ecg.setLibelle("Electrocardiogramme");
        ecg.setTarifBase(10000.0);

        LigneFacture l1 = new LigneFacture();
        l1.setDesignation("Consultation medicale");
        l1.setQuantite(1);
        l1.setPrixUnitaire(15000.0);
        l1.setTotalLigne(15000.0);
        l1.setFacture(facture);

        LigneFacture l2 = new LigneFacture();
        l2.setDesignation("Electrocardiogramme");
        l2.setQuantite(2);
        l2.setPrixUnitaire(10000.0);
        l2.setTotalLigne(20000.0);
        l2.setActeMedical(ecg);
        l2.setFacture(facture);

        facture.getLignes().add(l1);
        facture.getLignes().add(l2);

        byte[] pdfBytes = facturePdfService.genererPdf(facture);
        String pdfText = new String(pdfBytes, StandardCharsets.ISO_8859_1);

        assertTrue(pdfText.startsWith("%PDF-1.4"));
        assertTrue(pdfText.contains("(Libelle)"));
        assertTrue(pdfText.contains("(Quantite)"));
        assertTrue(pdfText.contains("(Prix unitaire)"));
        assertTrue(pdfText.contains("(Prix total)"));
        assertTrue(pdfText.contains("(Consultation medicale)"));
        assertTrue(pdfText.contains("(15000.00 FCFA)"));
        assertTrue(pdfText.contains("(Electrocardiogramme)"));
        assertTrue(pdfText.contains("(10000.00 FCFA)"));
        assertTrue(pdfText.contains("(20000.00 FCFA)"));
        assertTrue(pdfText.contains("1 0 0 1 355 592 Tm"));
        assertTrue(pdfText.contains("1 0 0 1 465 592 Tm"));
    }
}
