package gest_cabinet_back.service;

import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.DossierMedical;
import gest_cabinet_back.model.LignePrescription;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Prescription;
import gest_cabinet_back.model.RendezVous;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.cos.COSName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrdonnancePdfServiceTest {

    @Mock
    private FichierStorageService fichierStorageService;

    @InjectMocks
    private OrdonnancePdfService ordonnancePdfService;

    @Test
    void includesDoctorSignatureImageInGeneratedPdf() throws IOException {
        String signaturePath = "signature_medecin_7_550e8400-e29b-41d4-a716-446655440000.png";
        Medecin medecin = new Medecin();
        medecin.setPrenom("Aminata");
        medecin.setNom("Diallo");
        medecin.setEmail("doctor@example.com");
        medecin.setSignatureNumerique(signaturePath);

        Patient patient = new Patient();
        patient.setPrenom("Moussa");
        patient.setNom("Ba");

        DossierMedical dossierMedical = new DossierMedical();
        dossierMedical.setNumeroDossier("DOS-0001");
        dossierMedical.setPatient(patient);

        RendezVous rendezVous = new RendezVous();
        rendezVous.setMedecin(medecin);
        rendezVous.setPatient(patient);

        Consultation consultation = new Consultation();
        consultation.setRendezVous(rendezVous);
        consultation.setDossierMedical(dossierMedical);

        Prescription prescription = new Prescription();
        prescription.setId(12L);
        prescription.setConsultation(consultation);
        when(fichierStorageService.lireSignatureImage(signaturePath)).thenReturn(createPng());

        byte[] pdf = ordonnancePdfService.genererPdf(prescription);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            boolean containsSignatureImage = false;
            int imageCount = 0;
            int signatureImageWidth = 0;
            for (COSName name : document.getPage(0).getResources().getXObjectNames()) {
                if (document.getPage(0).getResources().getXObject(name) instanceof PDImageXObject image) {
                    containsSignatureImage = true;
                    imageCount++;
                    signatureImageWidth = image.getWidth();
                }
            }
            assertTrue(containsSignatureImage);
            assertTrue(imageCount == 1);
            assertTrue(signatureImageWidth < 600);
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("Médi"));
            assertTrue(text.contains("Cab"));
            assertTrue(text.contains("ORDONNANCE"));
            assertTrue(text.contains("Aminata Diallo"));
            assertTrue(text.contains("Moussa Ba"));
            assertTrue(text.contains("Signature et cachet"));
            assertTrue(!text.contains("Identifiant"));
            assertTrue(!text.contains("Dossier"));
            assertTrue(!text.contains("Valide jusqu'au"));
            assertTrue(!text.contains("Rx"));
            assertTrue(!text.contains("notre priorité"));
        }
    }

    @Test
    void continuesPrescriptionOnAdditionalPages() throws IOException {
        Medecin medecin = new Medecin();
        Patient patient = new Patient();
        RendezVous rendezVous = new RendezVous();
        rendezVous.setMedecin(medecin);
        rendezVous.setPatient(patient);

        Consultation consultation = new Consultation();
        consultation.setRendezVous(rendezVous);

        Prescription prescription = new Prescription();
        prescription.setId(13L);
        prescription.setConsultation(consultation);
        for (int index = 1; index <= 45; index++) {
            LignePrescription ligne = new LignePrescription();
            ligne.setMedicament("Medicament " + index);
            ligne.setPosologie("1 comprime matin et soir");
            ligne.setDureeTraitement("7 jours");
            prescription.addLigne(ligne);
        }

        byte[] pdf = ordonnancePdfService.genererPdf(prescription);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertTrue(document.getNumberOfPages() > 1);
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("Medicament 45"));
        }
    }

    private byte[] createPng() throws IOException {
        BufferedImage image = new BufferedImage(600, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(20, 45, 70));
        graphics.setStroke(new BasicStroke(8f));
        graphics.drawLine(65, 100, 535, 100);
        graphics.dispose();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
