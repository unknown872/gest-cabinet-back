package gest_cabinet_back.service;

import gest_cabinet_back.model.Consultation;
import gest_cabinet_back.model.DemandeExamen;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class ExamenPdfService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Génère un bon de demande d'examens au format PDF 1.4 pour les examens en attente d'une consultation.
     */
    public byte[] genererBonExamensPdf(Consultation consultation, List<DemandeExamen> demandes) {
        StringBuilder stream = new StringBuilder();

        Medecin medecin = consultation.getRendezVous().getMedecin();
        Patient patient = consultation.getDossierMedical().getPatient();

        String dateConsultationStr = consultation.getDateHeure() != null
                ? consultation.getDateHeure().format(DATE_TIME_FORMATTER)
                : LocalDateTime.now().format(DATE_TIME_FORMATTER);
        String dateEditionStr = LocalDateTime.now().format(DATE_TIME_FORMATTER);

        // Ligne sous en-tête
        stream.append("0.2 w\n");
        stream.append("0.1 0.4 0.7 RG\n");
        stream.append("40 795 515 2 re f\n");

        // En-tête Cabinet Médical
        stream.append("BT\n");
        stream.append("/F2 18 Tf\n");
        stream.append("0.1 0.3 0.6 rg\n");
        stream.append("40 810 Td (CABINET MEDICAL FORCE-N) Tj\n");
        stream.append("/F1 9 Tf\n");
        stream.append("0.3 0.3 0.3 rg\n");
        stream.append("0 -15 Td (Clinique Medicale & Soins Specialises | Contact: +221 33 000 00 00) Tj\n");
        stream.append("ET\n");

        // Titre du document
        stream.append("BT\n");
        stream.append("/F2 16 Tf\n");
        stream.append("0 0 0 rg\n");
        stream.append("165 765 Td (BON DE DEMANDE D'EXAMENS) Tj\n");
        stream.append("/F1 10 Tf\n");
        stream.append("45 -16 Td (Consultation N. ").append(consultation.getId()).append(") Tj\n");
        stream.append("ET\n");

        // Bloc Médecin (Gauche)
        stream.append("BT\n");
        stream.append("/F2 11 Tf\n");
        stream.append("40 720 Td (MEDECIN PRESCRIPTEUR) Tj\n");
        stream.append("/F1 10 Tf\n");
        stream.append("0 -14 Td (Dr. ")
                .append(escapePdf(medecin.getPrenom())).append(" ")
                .append(escapePdf(medecin.getNom())).append(") Tj\n");
        String specialite = (medecin.getSpecialites() != null && !medecin.getSpecialites().isEmpty())
                ? medecin.getSpecialites().get(0).getLibelle()
                : "Medecine Generale";
        stream.append("0 -13 Td (Specialite : ").append(escapePdf(specialite)).append(") Tj\n");
        stream.append("0 -13 Td (Email : ").append(escapePdf(medecin.getEmail())).append(") Tj\n");
        stream.append("ET\n");

        // Bloc Patient (Droite)
        stream.append("BT\n");
        stream.append("/F2 11 Tf\n");
        stream.append("320 720 Td (PATIENT) Tj\n");
        stream.append("/F1 10 Tf\n");
        stream.append("0 -14 Td (Nom : ").append(escapePdf(patient.getNom())).append(" ")
                .append(escapePdf(patient.getPrenom())).append(") Tj\n");
        String numDossier = consultation.getDossierMedical().getNumeroDossier();
        stream.append("0 -13 Td (Dossier N. : ").append(escapePdf(numDossier)).append(") Tj\n");
        stream.append("0 -13 Td (Consultation : ").append(dateConsultationStr).append(") Tj\n");
        stream.append("0 -13 Td (Date d'edition : ").append(dateEditionStr).append(") Tj\n");
        stream.append("ET\n");

        // Séparateur
        stream.append("0.5 w\n");
        stream.append("0.7 0.7 0.7 RG\n");
        stream.append("40 655 m 555 655 l S\n");

        // Titre de la liste des examens
        stream.append("BT\n");
        stream.append("/F2 12 Tf\n");
        stream.append("0.1 0.3 0.6 rg\n");
        stream.append("40 635 Td (EXAMENS DEMANDES (EN ATTENTE)) Tj\n");
        stream.append("ET\n");

        // Liste des demandes d'examens
        int y = 610;
        int index = 1;
        for (DemandeExamen demande : demandes) {
            if (y < 140) {
                break; // Limite simple pour 1 page
            }
            stream.append("BT\n");
            stream.append("/F2 11 Tf\n");
            stream.append("0 0 0 rg\n");
            stream.append("50 ").append(y).append(" Td (").append(index).append(". ")
                    .append(escapePdf(demande.getTypeExamen())).append(") Tj\n");

            stream.append("/F1 10 Tf\n");
            stream.append("0.2 0.2 0.2 rg\n");

            String dateDemandeStr = demande.getDateDemande() != null
                    ? demande.getDateDemande().format(DATE_TIME_FORMATTER)
                    : "-";
            stream.append("15 -14 Td (Demande le : ").append(dateDemandeStr)
                    .append(" | Statut : ").append(demande.getStatut().name()).append(") Tj\n");

            if (demande.getConsignes() != null && !demande.getConsignes().isBlank()) {
                stream.append("0 -13 Td (Consignes : ").append(escapePdf(demande.getConsignes())).append(") Tj\n");
                y -= 45;
            } else {
                y -= 32;
            }
            stream.append("ET\n");
            index++;
        }

        // Pied de page & Signature
        stream.append("0.5 w\n");
        stream.append("0.7 0.7 0.7 RG\n");
        stream.append("40 100 m 555 100 l S\n");

        stream.append("BT\n");
        stream.append("/F2 10 Tf\n");
        stream.append("0 0 0 rg\n");
        stream.append("380 80 Td (Signature et Cachet du Medecin) Tj\n");
        stream.append("/F1 9 Tf\n");
        stream.append("0 -14 Td (Dr. ").append(escapePdf(medecin.getPrenom())).append(" ")
                .append(escapePdf(medecin.getNom())).append(") Tj\n");

        stream.append("/F1 8 Tf\n");
        stream.append("0.5 0.5 0.5 rg\n");
        stream.append("40 30 Td (Document medical officiel genere par Gest-Cabinet Force-N - Bon d'examen.) Tj\n");
        stream.append("ET\n");

        return buildPdfDocument(stream.toString());
    }

    private String escapePdf(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
                .replaceAll("[\\r\\n]+", " ");
    }

    private byte[] buildPdfDocument(String contentStream) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            List<Integer> offsets = new ArrayList<>();

            out.write("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));

            offsets.add(out.size());
            out.write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n".getBytes(StandardCharsets.US_ASCII));

            offsets.add(out.size());
            out.write("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n".getBytes(StandardCharsets.US_ASCII));

            offsets.add(out.size());
            out.write("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>\nendobj\n".getBytes(StandardCharsets.US_ASCII));

            offsets.add(out.size());
            out.write("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n".getBytes(StandardCharsets.US_ASCII));

            offsets.add(out.size());
            out.write("5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>\nendobj\n".getBytes(StandardCharsets.US_ASCII));

            byte[] streamBytes = contentStream.getBytes(StandardCharsets.ISO_8859_1);
            offsets.add(out.size());
            out.write(("6 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n").getBytes(StandardCharsets.US_ASCII));
            out.write(streamBytes);
            out.write("\nendstream\nendobj\n".getBytes(StandardCharsets.US_ASCII));

            int xrefOffset = out.size();
            out.write("xref\n".getBytes(StandardCharsets.US_ASCII));
            out.write(("0 " + (offsets.size() + 1) + "\n").getBytes(StandardCharsets.US_ASCII));
            out.write("0000000000 65535 f \n".getBytes(StandardCharsets.US_ASCII));
            for (int offset : offsets) {
                out.write(String.format("%010d 00000 n \n", offset).getBytes(StandardCharsets.US_ASCII));
            }

            out.write("trailer\n".getBytes(StandardCharsets.US_ASCII));
            out.write(("<< /Size " + (offsets.size() + 1) + " /Root 1 0 R >>\n").getBytes(StandardCharsets.US_ASCII));
            out.write("startxref\n".getBytes(StandardCharsets.US_ASCII));
            out.write((xrefOffset + "\n%%EOF\n").getBytes(StandardCharsets.US_ASCII));

            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la construction du bon d'examen PDF", e);
        }
    }
}
