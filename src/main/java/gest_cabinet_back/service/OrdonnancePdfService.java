package gest_cabinet_back.service;

import gest_cabinet_back.model.LignePrescription;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Prescription;
import gest_cabinet_back.model.Specialite;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class OrdonnancePdfService {
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float MARGIN = 40f;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2;
    private static final float CONTENT_BOTTOM = 270f;
    private static final PDFont REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDFont BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final Color NAVY = new Color(31, 59, 75);
    private static final Color TEAL = new Color(17, 137, 137);
    private static final Color TEXT = new Color(60, 78, 88);
    private static final Color MUTED = new Color(112, 130, 139);
    private static final Color BORDER = new Color(220, 230, 233);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final FichierStorageService fichierStorageService;

    public OrdonnancePdfService(FichierStorageService fichierStorageService) {
        this.fichierStorageService = fichierStorageService;
    }

    public byte[] genererPdf(Prescription prescription) {
        try (PDDocument document = new PDDocument()) {
            Layout layout = new Layout(document, prescription);
            startPage(layout, true);

            drawPrescriptionHeading(layout);
            drawPrescriptionLines(layout, prescription.getLignes());

            String recommandations = prescription.getInstructionsGenerales();
            if (recommandations != null && !recommandations.isBlank()) {
                drawSectionHeading(layout, "RECOMMANDATIONS");
                drawWrappedParagraph(layout, recommandations, REGULAR, 10f, TEXT, MARGIN, CONTENT_WIDTH, 14f);
            }

            drawSignature(layout, prescription);
            finishPage(layout);

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la generation du PDF de l'ordonnance", e);
        }
    }

    private void drawPrescriptionHeading(Layout layout) throws IOException {
        drawCenteredText(layout.content, "PRESCRIPTION", BOLD, 11f, TEAL, layout.y);
        drawLine(layout.content, MARGIN, layout.y - 7f, PAGE_WIDTH - MARGIN, layout.y - 7f, BORDER, 0.8f);
        layout.y -= 25f;
    }

    private void drawSectionHeading(Layout layout, String heading) throws IOException {
        ensureSpace(layout, 35f);
        drawText(layout.content, heading, BOLD, 10f, TEAL, MARGIN, layout.y);
        drawLine(layout.content, MARGIN, layout.y - 7f, PAGE_WIDTH - MARGIN, layout.y - 7f, BORDER, 0.8f);
        layout.y -= 24f;
    }

    private void drawPrescriptionLines(Layout layout, List<LignePrescription> lignes) throws IOException {
        if (lignes == null) {
            return;
        }

        int index = 1;
        for (LignePrescription ligne : lignes) {
            String nom = valueOrDash(ligne.getMedicament());
            List<String> detailLines = new ArrayList<>();
            detailLines.add("Posologie : " + valueOrDash(ligne.getPosologie())
                    + "    Duree : " + valueOrDash(ligne.getDureeTraitement()));
            if (ligne.getInstructions() != null && !ligne.getInstructions().isBlank()) {
                detailLines.add("Instructions : " + ligne.getInstructions().trim());
            }

            float estimatedHeight = 24f;
            for (String details : detailLines) {
                estimatedHeight += wrapText(details, REGULAR, 9.5f, CONTENT_WIDTH - 18f).size() * 13f;
            }
            ensureSpace(layout, estimatedHeight + 8f);

            drawText(layout.content, index + ". " + nom, BOLD, 11f, NAVY, MARGIN + 4f, layout.y);
            layout.y -= 17f;
            for (String details : detailLines) {
                drawWrappedParagraph(layout, details, REGULAR, 9.5f, TEXT, MARGIN + 14f, CONTENT_WIDTH - 18f, 13f);
            }
            layout.y -= 5f;
            drawLine(layout.content, MARGIN + 4f, layout.y, PAGE_WIDTH - MARGIN - 4f, layout.y, BORDER, 0.6f);
            layout.y -= 13f;
            index++;
        }
    }

    private void drawWrappedParagraph(
            Layout layout,
            String value,
            PDFont font,
            float fontSize,
            Color color,
            float x,
            float width,
            float lineHeight
    ) throws IOException {
        for (String line : wrapText(value, font, fontSize, width)) {
            ensureSpace(layout, lineHeight);
            drawText(layout.content, line, font, fontSize, color, x, layout.y);
            layout.y -= lineHeight;
        }
    }

    private void drawSignature(Layout layout, Prescription prescription) throws IOException {
        float imageWidth = 300f;
        float imageHeight = 120f;
        float x = PAGE_WIDTH - MARGIN - imageWidth;
        float lineY = 122f;

        Medecin medecin = prescription.getConsultation().getRendezVous().getMedecin();
        byte[] signature = fichierStorageService.lireSignatureImage(medecin.getSignatureNumerique());
        if (signature != null && signature.length > 0) {
            signature = recadrerSignature(signature);
            PDImageXObject image = PDImageXObject.createFromByteArray(
                    layout.document,
                    signature,
                    "signature-medecin"
            );
            float ratio = Math.min(imageWidth / image.getWidth(), imageHeight / image.getHeight());
            float renderedWidth = image.getWidth() * ratio;
            float renderedHeight = image.getHeight() * ratio;
            layout.content.drawImage(
                    image,
                    x + (imageWidth - renderedWidth) / 2f,
                    lineY + 6f,
                    renderedWidth,
                    renderedHeight
            );
        } else {
            drawText(layout.content, "Signature non renseignee", REGULAR, 8f, MUTED, x + 5f, lineY + 36f);
        }

        drawLine(layout.content, x, lineY, PAGE_WIDTH - MARGIN, lineY, NAVY, 0.8f);
        drawText(
                layout.content,
                "Signature et cachet - Dr. " + medecin.getPrenom() + " " + medecin.getNom(),
                BOLD,
                8f,
                MUTED,
                x,
                lineY - 13f
        );
    }

    private byte[] recadrerSignature(byte[] imageBytes) throws IOException {
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(imageBytes));
        if (source == null) {
            throw new IOException("L'image de signature du medecin ne peut pas etre lue.");
        }

        int left = source.getWidth();
        int top = source.getHeight();
        int right = -1;
        int bottom = -1;
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int pixel = source.getRGB(x, y);
                int alpha = (pixel >>> 24) & 0xff;
                int red = (pixel >>> 16) & 0xff;
                int green = (pixel >>> 8) & 0xff;
                int blue = pixel & 0xff;
                if (alpha > 16 && (alpha < 245 || red < 245 || green < 245 || blue < 245)) {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        if (right < left || bottom < top) {
            return imageBytes;
        }

        int padding = Math.max(4, Math.max(source.getWidth(), source.getHeight()) / 40);
        left = Math.max(0, left - padding);
        top = Math.max(0, top - padding);
        right = Math.min(source.getWidth() - 1, right + padding);
        bottom = Math.min(source.getHeight() - 1, bottom + padding);
        int width = right - left + 1;
        int height = bottom - top + 1;
        if (width == source.getWidth() && height == source.getHeight()) {
            return imageBytes;
        }

        BufferedImage cropped = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = cropped.createGraphics();
        graphics.drawImage(source, 0, 0, width, height, left, top, right + 1, bottom + 1, null);
        graphics.dispose();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(cropped, "png", output)) {
            throw new IOException("L'image de signature recadree ne peut pas etre encodee.");
        }
        return output.toByteArray();
    }

    private void startPage(Layout layout, boolean firstPage) throws IOException {
        finishPage(layout);
        PDPage page = new PDPage(PDRectangle.A4);
        layout.document.addPage(page);
        layout.content = new PDPageContentStream(layout.document, page);

        layout.content.setNonStrokingColor(NAVY);
        layout.content.addRect(0f, 824f, PAGE_WIDTH, 18f);
        layout.content.fill();
        layout.content.setNonStrokingColor(new Color(190, 224, 240));
        layout.content.addRect(0f, 817f, PAGE_WIDTH, 5f);
        layout.content.fill();
        drawMediCabLogo(layout.content, MARGIN, 736f, 0.62f);
        Medecin medecin = layout.prescription.getConsultation().getRendezVous().getMedecin();
        drawText(
                layout.content,
                "Dr. " + medecin.getPrenom() + " " + medecin.getNom(),
                BOLD,
                10f,
                NAVY,
                91f,
                749f
        );
        drawHeaderLines(
                layout.content,
                "Specialite : " + specialites(medecin),
                91f,
                734f,
                242f
        );

        float contactY = 763f;
        contactY = drawHeaderLines(
                layout.content,
                "Tel. " + valueOrDash(medecin.getTelephone()),
                358f,
                contactY,
                197f
        );
        contactY = drawHeaderLines(
                layout.content,
                "Email : " + valueOrDash(medecin.getEmail()),
                358f,
                contactY - 2f,
                197f
        );
        contactY = drawHeaderLines(
                layout.content,
                "Adresse : " + valueOrDash(medecin.getAdresse()),
                358f,
                contactY - 2f,
                197f
        );

        float pulseY = Math.min(703f, contactY - 14f);
        float titleY = pulseY - 31f;
        float patientNameY = titleY - 32f;
        drawPulseRule(layout.content, pulseY);
        drawCenteredText(
                layout.content,
                firstPage ? "ORDONNANCE" : "SUITE DE L'ORDONNANCE",
                BOLD,
                14f,
                NAVY,
                titleY
        );
        drawPatientDetails(layout, firstPage, patientNameY);
    }

    private void finishPage(Layout layout) throws IOException {
        if (layout.content == null) {
            return;
        }
        layout.content.close();
        layout.content = null;
    }

    private void drawPatientDetails(Layout layout, boolean firstPage, float nameY) throws IOException {
        Patient patient = layout.prescription.getConsultation().getRendezVous().getPatient();
        drawText(layout.content, "Nom et prenom :", BOLD, 9f, NAVY, MARGIN, nameY);
        drawText(
                layout.content,
                patient.getPrenom() + " " + patient.getNom(),
                REGULAR,
                9f,
                TEXT,
                121f,
                nameY
        );
        drawText(layout.content, "Date :", BOLD, 9f, NAVY, 366f, nameY);
        drawText(
                layout.content,
                formatDate(layout.prescription.getDateEmission()),
                REGULAR,
                9f,
                TEXT,
                402f,
                nameY
        );
        drawLine(layout.content, 121f, nameY - 6f, 348f, nameY - 6f, BORDER, 0.6f);
        drawLine(layout.content, 402f, nameY - 6f, PAGE_WIDTH - MARGIN, nameY - 6f, BORDER, 0.6f);

        if (firstPage) {
            float ageY = nameY - 24f;
            drawText(layout.content, "Age :", BOLD, 9f, NAVY, MARGIN, ageY);
            drawText(layout.content, age(patient, layout.prescription), REGULAR, 9f, TEXT, 75f, ageY);
            drawLine(layout.content, 75f, ageY - 6f, 178f, ageY - 6f, BORDER, 0.6f);

            drawText(layout.content, "Adresse :", BOLD, 9f, NAVY, 190f, ageY);
            List<String> addressLines = wrapText(
                    valueOrDash(patient.getAdresse()),
                    REGULAR,
                    9f,
                    PAGE_WIDTH - MARGIN - 245f
            );
            float addressY = ageY;
            for (String line : addressLines) {
                drawText(layout.content, line, REGULAR, 9f, TEXT, 238f, addressY);
                drawLine(
                        layout.content,
                        238f,
                        addressY - 6f,
                        PAGE_WIDTH - MARGIN,
                        addressY - 6f,
                        BORDER,
                        0.6f
                );
                addressY -= 12f;
            }
            float dividerY = addressY - 2f;
            drawLine(layout.content, MARGIN, dividerY, PAGE_WIDTH - MARGIN, dividerY, BORDER, 0.8f);
            layout.y = dividerY - 17f;
        } else {
            float dividerY = nameY - 37f;
            drawLine(layout.content, MARGIN, dividerY, PAGE_WIDTH - MARGIN, dividerY, BORDER, 0.8f);
            layout.y = dividerY - 17f;
        }
    }

    private float drawHeaderLines(
            PDPageContentStream content,
            String value,
            float x,
            float y,
            float maxWidth
    ) throws IOException {
        List<String> lines = wrapText(value, REGULAR, 8f, maxWidth);
        for (String line : lines) {
            drawText(content, line, REGULAR, 8f, TEXT, x, y);
            y -= 10f;
        }
        return y;
    }

    private void drawMediCabLogo(
            PDPageContentStream content,
            float x,
            float y,
            float scale
    ) throws IOException {
        content.setNonStrokingColor(new Color(217, 95, 104));
        content.moveTo(logoX(x, 37f, scale), logoY(y, 53f, scale));
        content.curveTo(
                logoX(x, 33f, scale), logoY(y, 50f, scale),
                logoX(x, 14f, scale), logoY(y, 39f, scale),
                logoX(x, 14f, scale), logoY(y, 28f, scale)
        );
        content.curveTo(
                logoX(x, 14f, scale), logoY(y, 21.925f, scale),
                logoX(x, 18.925f, scale), logoY(y, 17f, scale),
                logoX(x, 25f, scale), logoY(y, 17f, scale)
        );
        content.curveTo(
                logoX(x, 30.4f, scale), logoY(y, 17f, scale),
                logoX(x, 34f, scale), logoY(y, 20.5f, scale),
                logoX(x, 37f, scale), logoY(y, 24f, scale)
        );
        content.curveTo(
                logoX(x, 40f, scale), logoY(y, 20.5f, scale),
                logoX(x, 43.6f, scale), logoY(y, 17f, scale),
                logoX(x, 49f, scale), logoY(y, 17f, scale)
        );
        content.curveTo(
                logoX(x, 55.075f, scale), logoY(y, 17f, scale),
                logoX(x, 60f, scale), logoY(y, 21.925f, scale),
                logoX(x, 60f, scale), logoY(y, 28f, scale)
        );
        content.curveTo(
                logoX(x, 60f, scale), logoY(y, 39f, scale),
                logoX(x, 41f, scale), logoY(y, 50f, scale),
                logoX(x, 37f, scale), logoY(y, 53f, scale)
        );
        content.closePath();
        content.fill();

        content.setStrokingColor(NAVY);
        content.setLineWidth(4f * scale);
        content.moveTo(logoX(x, 7f, scale), logoY(y, 8f, scale));
        content.lineTo(logoX(x, 7f, scale), logoY(y, 23f, scale));
        content.curveTo(
                logoX(x, 7f, scale), logoY(y, 31.837f, scale),
                logoX(x, 14.163f, scale), logoY(y, 39f, scale),
                logoX(x, 23f, scale), logoY(y, 39f, scale)
        );
        content.lineTo(logoX(x, 27f, scale), logoY(y, 39f, scale));
        content.lineTo(logoX(x, 31f, scale), logoY(y, 33f, scale));
        content.lineTo(logoX(x, 36f, scale), logoY(y, 45f, scale));
        content.lineTo(logoX(x, 42f, scale), logoY(y, 29f, scale));
        content.lineTo(logoX(x, 46f, scale), logoY(y, 39f, scale));
        content.lineTo(logoX(x, 50f, scale), logoY(y, 39f, scale));
        content.curveTo(
                logoX(x, 58.837f, scale), logoY(y, 39f, scale),
                logoX(x, 66f, scale), logoY(y, 31.837f, scale),
                logoX(x, 66f, scale), logoY(y, 23f, scale)
        );
        content.lineTo(logoX(x, 66f, scale), logoY(y, 18f, scale));
        content.stroke();

        drawLogoCircle(content, x, y, 7f, 7f, 5f, scale);
        drawLogoCircle(content, x, y, 66f, 17f, 6f, scale);

        float wordmarkX = 91f;
        float wordmarkSize = 15f;
        float wordmarkY = y + 32f;
        String firstPart = "Médi";
        drawText(content, firstPart, BOLD, wordmarkSize, NAVY, wordmarkX, wordmarkY);
        float firstPartWidth = BOLD.getStringWidth(firstPart) * wordmarkSize / 1000f;
        drawText(content, "Cab", BOLD, wordmarkSize, TEAL, wordmarkX + firstPartWidth, wordmarkY);
    }

    private void drawLogoCircle(
            PDPageContentStream content,
            float x,
            float y,
            float centerX,
            float centerY,
            float radius,
            float scale
    ) throws IOException {
        float control = radius * 0.5522848f;
        content.setNonStrokingColor(TEAL);
        content.moveTo(logoX(x, centerX + radius, scale), logoY(y, centerY, scale));
        content.curveTo(
                logoX(x, centerX + radius, scale), logoY(y, centerY - control, scale),
                logoX(x, centerX + control, scale), logoY(y, centerY - radius, scale),
                logoX(x, centerX, scale), logoY(y, centerY - radius, scale)
        );
        content.curveTo(
                logoX(x, centerX - control, scale), logoY(y, centerY - radius, scale),
                logoX(x, centerX - radius, scale), logoY(y, centerY - control, scale),
                logoX(x, centerX - radius, scale), logoY(y, centerY, scale)
        );
        content.curveTo(
                logoX(x, centerX - radius, scale), logoY(y, centerY + control, scale),
                logoX(x, centerX - control, scale), logoY(y, centerY + radius, scale),
                logoX(x, centerX, scale), logoY(y, centerY + radius, scale)
        );
        content.curveTo(
                logoX(x, centerX + control, scale), logoY(y, centerY + radius, scale),
                logoX(x, centerX + radius, scale), logoY(y, centerY + control, scale),
                logoX(x, centerX + radius, scale), logoY(y, centerY, scale)
        );
        content.closePath();
        content.fill();
    }

    private float logoX(float x, float coordinate, float scale) {
        return x + coordinate * scale;
    }

    private float logoY(float bottomY, float coordinate, float scale) {
        return bottomY + (53f - coordinate) * scale;
    }

    private void drawPulseRule(PDPageContentStream content, float y) throws IOException {
        float center = PAGE_WIDTH / 2f;
        drawLine(content, MARGIN, y, center - 13f, y, new Color(120, 159, 185), 1f);
        drawLine(content, center - 13f, y, center - 7f, y + 5f, new Color(120, 159, 185), 1f);
        drawLine(content, center - 7f, y + 5f, center - 2f, y - 6f, new Color(120, 159, 185), 1f);
        drawLine(content, center - 2f, y - 6f, center + 3f, y + 3f, new Color(120, 159, 185), 1f);
        drawLine(content, center + 3f, y + 3f, center + 8f, y, new Color(120, 159, 185), 1f);
        drawLine(content, center + 8f, y, PAGE_WIDTH - MARGIN, y, new Color(120, 159, 185), 1f);
    }

    private void drawCenteredText(
            PDPageContentStream content,
            String value,
            PDFont font,
            float fontSize,
            Color color,
            float y
    ) throws IOException {
        float width = font.getStringWidth(normalizePdfText(value)) * fontSize / 1000f;
        drawText(content, value, font, fontSize, color, (PAGE_WIDTH - width) / 2f, y);
    }

    private String age(Patient patient, Prescription prescription) {
        LocalDate birthDate = patient.getDateNaissance();
        if (birthDate == null) {
            return "-";
        }
        LocalDate referenceDate = prescription.getDateEmission() == null
                ? LocalDate.now()
                : prescription.getDateEmission().toLocalDate();
        long years = ChronoUnit.YEARS.between(birthDate, referenceDate);
        return years < 0 ? "-" : years + " ans";
    }

    private void ensureSpace(Layout layout, float height) throws IOException {
        if (layout.y - height < CONTENT_BOTTOM) {
            startPage(layout, false);
        }
    }

    private void drawText(
            PDPageContentStream content,
            String value,
            PDFont font,
            float fontSize,
            Color color,
            float x,
            float y
    ) throws IOException {
        content.beginText();
        content.setFont(font, fontSize);
        content.setNonStrokingColor(color);
        content.newLineAtOffset(x, y);
        content.showText(normalizePdfText(value));
        content.endText();
    }

    private void drawLine(
            PDPageContentStream content,
            float x1,
            float y1,
            float x2,
            float y2,
            Color color,
            float width
    ) throws IOException {
        content.setStrokingColor(color);
        content.setLineWidth(width);
        content.moveTo(x1, y1);
        content.lineTo(x2, y2);
        content.stroke();
    }

    private List<String> wrapText(String value, PDFont font, float fontSize, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        String normalized = normalizePdfText(value == null ? "" : value).trim();
        if (normalized.isEmpty()) {
            return List.of("-");
        }

        for (String paragraph : normalized.split("\\R")) {
            String current = "";
            for (String word : paragraph.split("\\s+")) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (font.getStringWidth(candidate) * fontSize / 1000f <= maxWidth) {
                    current = candidate;
                } else {
                    if (!current.isEmpty()) {
                        lines.add(current);
                    }
                    current = word;
                }
            }
            if (!current.isEmpty()) {
                lines.add(current);
            }
        }
        return lines.isEmpty() ? List.of("-") : lines;
    }

    private String normalizePdfText(String value) {
        return value
                .replace('\u00a0', ' ')
                .replace('\u2018', '\'')
                .replace('\u2019', '\'')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace("\u2026", "...");
    }

    private String valueOrDash(Object value) {
        if (value == null || value.toString().isBlank()) {
            return "-";
        }
        return value.toString().trim();
    }

    private String specialites(Medecin medecin) {
        if (medecin.getSpecialites() == null || medecin.getSpecialites().isEmpty()) {
            return "-";
        }
        return medecin.getSpecialites().stream()
                .map(Specialite::getLibelle)
                .filter(value -> value != null && !value.isBlank())
                .reduce((first, second) -> first + ", " + second)
                .orElse("-");
    }

    private String formatDate(LocalDateTime date) {
        return date == null ? "-" : date.toLocalDate().format(DATE_FORMAT);
    }

    private static final class Layout {
        private final PDDocument document;
        private final Prescription prescription;
        private PDPageContentStream content;
        private float y;

        private Layout(PDDocument document, Prescription prescription) {
            this.document = document;
            this.prescription = prescription;
        }
    }
}
