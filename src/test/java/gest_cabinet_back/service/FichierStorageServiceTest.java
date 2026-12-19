package gest_cabinet_back.service;

import gest_cabinet_back.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FichierStorageServiceTest {

    @TempDir
    Path tempDir;

    private FichierStorageService fichierStorageService;

    @BeforeEach
    void setUp() {
        fichierStorageService = new FichierStorageService(tempDir.resolve("uploads").toString());
    }

    @Test
    void storesSignatureAsPngAndReturnsItsDataUrl() throws IOException {
        String signature = signaturePngDataUrl();

        String filename = fichierStorageService.stockerSignatureMedecin(42L, signature);
        Path storedFile = tempDir.resolve("uploads")
                .resolve("signatures-medecins")
                .resolve(filename);

        assertTrue(Files.exists(storedFile));
        assertEquals(signature, fichierStorageService.lireSignatureNumerique(filename));

        fichierStorageService.supprimerSignatureNumerique(filename);
        assertFalse(Files.exists(storedFile));
    }

    @Test
    void rejectsNonPngSignatureData() {
        assertThrows(BadRequestException.class, () ->
                fichierStorageService.stockerSignatureMedecin(42L, "data:image/png;base64,YQ=="));
    }

    private String signaturePngDataUrl() throws IOException {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
    }
}
