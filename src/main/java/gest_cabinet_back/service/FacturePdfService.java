package gest_cabinet_back.service;

import gest_cabinet_back.model.Facture;
import gest_cabinet_back.model.LigneFacture;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Reglement;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class FacturePdfService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Génère un document PDF 1.4 conforme pour une facture médicale.
     */
    public byte[] genererPdf(Facture facture) {
        StringBuilder stream = new StringBuilder();

        Medecin medecin = facture.getConsultation().getRendezVous().getMedecin();
        Patient patient = facture.getConsultation().getDossierMedical().getPatient();
        String numDossier = facture.getConsultation().getDossierMedical().getNumeroDossier();

        String dateEmissionStr = facture.getDateEmission() != null
                ? facture.getDateEmission().format(DATE_TIME_FORMATTER)
                : "-";
        String dateConsultStr = facture.getConsultation().getDateHeure() != null
                ? facture.getConsultation().getDateHeure().format(DATE_TIME_FORMATTER)
                : "-";

        double montantTotal = facture.getMontantTotal() != null ? facture.getMontantTotal() : 0.0;
        double montantRegle = facture.getMontantRegle() != null ? facture.getMontantRegle() : 0.0;
        double resteAPayer = Math.max(0.0, montantTotal - montantRegle);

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

        // Titre de la facture
        stream.append("BT\n");
        stream.append("/F2 16 Tf\n");
        stream.append("0 0 0 rg\n");
        stream.append("215 765 Td (FACTURE MEDICALE) Tj\n");
        stream.append("/F1 10 Tf\n");
        stream.append("-15 -16 Td (Facture N. ").append(escapePdf(facture.getNumeroFacture()))
                .append(" | Statut : ").append(escapePdf(facture.getStatut().name())).append(") Tj\n");
        stream.append("ET\n");

        // Bloc Consultation / Médecin (Gauche)
        stream.append("BT\n");
        stream.append("/F2 11 Tf\n");
        stream.append("40 720 Td (CONSULTATION & PRATICIEN) Tj\n");
        stream.append("/F1 10 Tf\n");
        stream.append("0 -14 Td (Dr. ")
                .append(escapePdf(medecin.getPrenom())).append(" ")
                .append(escapePdf(medecin.getNom())).append(") Tj\n");
        stream.append("0 -13 Td (Date consultation : ").append(dateConsultStr).append(") Tj\n");
        stream.append("0 -13 Td (Date d'emission : ").append(dateEmissionStr).append(") Tj\n");
        stream.append("ET\n");

        // Bloc Patient (Droite)
        stream.append("BT\n");
        stream.append("/F2 11 Tf\n");
        stream.append("320 720 Td (PATIENT) Tj\n");
        stream.append("/F1 10 Tf\n");
        stream.append("0 -14 Td (Nom : ").append(escapePdf(patient.getNom())).append(" ")
                .append(escapePdf(patient.getPrenom())).append(") Tj\n");
        stream.append("0 -13 Td (Dossier N. : ").append(escapePdf(numDossier)).append(") Tj\n");
        if (patient.getTelephone() != null && !patient.getTelephone().isBlank()) {
            stream.append("0 -13 Td (Tel : ").append(escapePdf(patient.getTelephone())).append(") Tj\n");
        }
        stream.append("ET\n");

        // Séparateur
        stream.append("0.5 w\n");
        stream.append("0.7 0.7 0.7 RG\n");
        stream.append("40 655 m 555 655 l S\n");

        // En-tête tableau des actes
        stream.append("BT\n");
        stream.append("/F2 11 Tf\n");
        stream.append("0.1 0.3 0.6 rg\n");
        stream.append("40 635 Td (DETAIL DES PRESTATIONS) Tj\n");
        stream.append("ET\n");

        stream.append("BT\n");
        stream.append("/F2 10 Tf\n");
        stream.append("0 0 0 rg\n");
        stream.append("1 0 0 1 40 615 Tm (Libelle) Tj\n");
        stream.append("1 0 0 1 285 615 Tm (Quantite) Tj\n");
        stream.append("1 0 0 1 355 615 Tm (Prix unitaire) Tj\n");
        stream.append("1 0 0 1 465 615 Tm (Prix total) Tj\n");
        stream.append("ET\n");

        stream.append("0.5 w\n");
        stream.append("0.8 0.8 0.8 RG\n");
        stream.append("40 608 m 555 608 l S\n");

        int y = 592;
        for (LigneFacture ligne : facture.getLignes()) {
            if (y < 240) {
                break;
            }
            String libelle = (ligne.getDesignation() != null && !ligne.getDesignation().isBlank())
                    ? ligne.getDesignation()
                    : (ligne.getActeMedical() != null && ligne.getActeMedical().getLibelle() != null
                    ? ligne.getActeMedical().getLibelle()
                    : "-");
            if (libelle.length() > 40) {
                libelle = libelle.substring(0, 37) + "...";
            }
            int qte = ligne.getQuantite() != null ? ligne.getQuantite() : 1;
            double pu = ligne.getPrixUnitaire() != null ? ligne.getPrixUnitaire() : 0.0;
            double total = ligne.getTotalLigne() != null ? ligne.getTotalLigne() : (qte * pu);

            stream.append("BT\n");
            stream.append("/F1 10 Tf\n");
            stream.append("0.15 0.15 0.15 rg\n");
            stream.append("1 0 0 1 40 ").append(y).append(" Tm (").append(escapePdf(libelle)).append(") Tj\n");
            stream.append("1 0 0 1 285 ").append(y).append(" Tm (").append(qte).append(") Tj\n");
            stream.append("1 0 0 1 355 ").append(y).append(" Tm (").append(formatMontant(pu)).append(" FCFA) Tj\n");
            stream.append("1 0 0 1 465 ").append(y).append(" Tm (").append(formatMontant(total)).append(" FCFA) Tj\n");
            stream.append("ET\n");
            y -= 18;
        }

        // Séparateur totaux
        y -= 6;
        stream.append("0.5 w\n");
        stream.append("0.5 0.5 0.5 RG\n");
        stream.append("320 ").append(y).append(" m 555 ").append(y).append(" l S\n");

        y -= 18;
        stream.append("BT\n");
        stream.append("/F2 11 Tf\n");
        stream.append("0 0 0 rg\n");
        stream.append("320 ").append(y).append(" Td (Montant Total : ").append(formatMontant(montantTotal)).append(" FCFA) Tj\n");
        stream.append("/F1 10 Tf\n");
        stream.append("0 -16 Td (Montant Regle : ").append(formatMontant(montantRegle)).append(" FCFA) Tj\n");
        stream.append("/F2 10 Tf\n");
        stream.append("0 -16 Td (Reste a Payer : ").append(formatMontant(resteAPayer)).append(" FCFA) Tj\n");
        stream.append("ET\n");

        // Historique des règlements
        if (facture.getReglements() != null && !facture.getReglements().isEmpty() && y > 150) {
            y -= 62;
            stream.append("BT\n");
            stream.append("/F2 11 Tf\n");
            stream.append("0.1 0.3 0.6 rg\n");
            stream.append("40 ").append(y).append(" Td (REGLEMENTS ENREGISTRES) Tj\n");
            stream.append("ET\n");
            y -= 16;

            for (Reglement reglement : facture.getReglements()) {
                if (y < 90) {
                    break;
                }
                String dateRegStr = reglement.getDateReglement() != null
                        ? reglement.getDateReglement().format(DATE_TIME_FORMATTER)
                        : "-";
                String ref = (reglement.getReference() != null && !reglement.getReference().isBlank())
                        ? " | Ref: " + reglement.getReference()
                        : "";
                stream.append("BT\n");
                stream.append("/F1 9 Tf\n");
                stream.append("0.2 0.2 0.2 rg\n");
                stream.append("45 ").append(y).append(" Td (- ")
                        .append(dateRegStr)
                        .append(" | ").append(escapePdf(reglement.getModePaiement().name()))
                        .append(" | ").append(formatMontant(reglement.getMontant())).append(" FCFA")
                        .append(escapePdf(ref))
                        .append(") Tj\n");
                stream.append("ET\n");
                y -= 14;
            }
        }

        // Pied de page
        stream.append("0.5 w\n");
        stream.append("0.7 0.7 0.7 RG\n");
        stream.append("40 70 m 555 70 l S\n");
        stream.append("BT\n");
        stream.append("/F1 8 Tf\n");
        stream.append("0.5 0.5 0.5 rg\n");
        stream.append("40 40 Td (Facture generee par Gest-Cabinet Force-N - Merci de votre confiance.) Tj\n");
        stream.append("ET\n");

        return buildPdfDocument(stream.toString());
    }

    private String formatMontant(double value) {
        return String.format(Locale.US, "%.2f", value);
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
            throw new RuntimeException("Erreur lors de la construction du PDF de facture", e);
        }
    }
}
