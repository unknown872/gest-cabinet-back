package gest_cabinet_back.service;

import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.RessourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FichierStorageService {

    private static final Set<String> EXTENSIONS_AUTORISEES = Set.of("pdf", "jpg", "jpeg", "png");
    private static final String SIGNATURE_DATA_URL_PREFIX = "data:image/png;base64,";
    private static final int MAX_SIGNATURE_SIZE_BYTES = 2 * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };
    private static final Map<String, String> CONTENT_TYPES_PAR_EXTENSION = Map.of(
            "pdf", MediaType.APPLICATION_PDF_VALUE,
            "jpg", MediaType.IMAGE_JPEG_VALUE,
            "jpeg", MediaType.IMAGE_JPEG_VALUE,
            "png", MediaType.IMAGE_PNG_VALUE
    );

    private final Path examensRootLocation;
    private final Path dossiersMedicauxRootLocation;
    private final Path signaturesMedecinsRootLocation;

    public FichierStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.examensRootLocation = Paths.get(uploadDir, "examens").toAbsolutePath().normalize();
        this.dossiersMedicauxRootLocation = Paths.get(uploadDir, "dossiers-medicaux")
                .toAbsolutePath().normalize();
        this.signaturesMedecinsRootLocation = Paths.get(uploadDir, "signatures-medecins")
                .toAbsolutePath().normalize();
    }

    public String stockerSignatureMedecin(Long medecinId, String dataUrl) {
        if (medecinId == null || dataUrl == null || !dataUrl.startsWith(SIGNATURE_DATA_URL_PREFIX)) {
            throw new BadRequestException("La signature doit être une image PNG valide.");
        }

        String encodedImage = dataUrl.substring(SIGNATURE_DATA_URL_PREFIX.length());
        int maxEncodedLength = ((MAX_SIGNATURE_SIZE_BYTES + 2) / 3) * 4;
        if (encodedImage.isBlank() || encodedImage.length() > maxEncodedLength) {
            throw new BadRequestException("La signature PNG est vide ou dépasse la taille maximale autorisée.");
        }

        byte[] imageBytes;
        try {
            imageBytes = Base64.getDecoder().decode(encodedImage);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("La signature PNG est invalide.");
        }

        if (imageBytes.length == 0 || imageBytes.length > MAX_SIGNATURE_SIZE_BYTES || !isPng(imageBytes)) {
            throw new BadRequestException("La signature doit être une image PNG valide de moins de 2 Mo.");
        }

        String storedFilename = "signature_medecin_" + medecinId + "_" + UUID.randomUUID() + ".png";
        try {
            Files.createDirectories(signaturesMedecinsRootLocation);
            Path targetPath = resoudreCheminSecurise(signaturesMedecinsRootLocation, storedFilename);
            Files.write(targetPath, imageBytes, StandardOpenOption.CREATE_NEW);
            return storedFilename;
        } catch (IOException exception) {
            throw new RuntimeException("Erreur lors de l'enregistrement de la signature du médecin.", exception);
        }
    }

    public String lireSignatureNumerique(String storedValue) {
        if (storedValue == null || storedValue.isBlank()) {
            return null;
        }
        if (storedValue.startsWith(SIGNATURE_DATA_URL_PREFIX) || !isStoredSignatureFilename(storedValue)) {
            return storedValue;
        }

        Path filePath = resoudreCheminSecurise(signaturesMedecinsRootLocation, storedValue);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new RessourceNotFoundException("Fichier de signature introuvable.");
        }
        try {
            return SIGNATURE_DATA_URL_PREFIX + Base64.getEncoder().encodeToString(Files.readAllBytes(filePath));
        } catch (IOException exception) {
            throw new RuntimeException("Erreur lors de la lecture de la signature du médecin.", exception);
        }
    }

    public byte[] lireSignatureImage(String storedValue) {
        if (storedValue == null || storedValue.isBlank()) {
            return null;
        }
        if (storedValue.startsWith(SIGNATURE_DATA_URL_PREFIX)) {
            try {
                byte[] imageBytes = Base64.getDecoder().decode(
                        storedValue.substring(SIGNATURE_DATA_URL_PREFIX.length()));
                if (imageBytes.length == 0 || imageBytes.length > MAX_SIGNATURE_SIZE_BYTES || !isPng(imageBytes)) {
                    throw new BadRequestException("La signature PNG enregistrée est invalide.");
                }
                return imageBytes;
            } catch (IllegalArgumentException exception) {
                throw new BadRequestException("La signature PNG enregistrée est invalide.");
            }
        }
        if (!isStoredSignatureFilename(storedValue)) {
            return null;
        }

        Path filePath = resoudreCheminSecurise(signaturesMedecinsRootLocation, storedValue);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new RessourceNotFoundException("Fichier de signature introuvable.");
        }
        try {
            return Files.readAllBytes(filePath);
        } catch (IOException exception) {
            throw new RuntimeException("Erreur lors de la lecture de la signature du médecin.", exception);
        }
    }

    public void supprimerSignatureNumerique(String storedValue) {
        if (storedValue == null || !isStoredSignatureFilename(storedValue)) {
            return;
        }
        try {
            Files.deleteIfExists(resoudreCheminSecurise(signaturesMedecinsRootLocation, storedValue));
        } catch (IOException exception) {
            throw new RuntimeException("Erreur lors de la suppression de la signature du médecin.", exception);
        }
    }

    private boolean isPng(byte[] imageBytes) {
        if (imageBytes.length < PNG_SIGNATURE.length) {
            return false;
        }
        for (int index = 0; index < PNG_SIGNATURE.length; index++) {
            if (imageBytes[index] != PNG_SIGNATURE[index]) {
                return false;
            }
        }
        return true;
    }

    private boolean isStoredSignatureFilename(String value) {
        return value.matches("signature_medecin_\\d+_[0-9a-fA-F-]{36}\\.png");
    }

    /**
     * Valide et stocke un fichier de résultat d'examen (PDF, JPEG, PNG) et retourne le nom de fichier généré.
     */
    public String stockerFichierResultatExamen(Long demandeId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Le fichier à téléverser est obligatoire et ne peut pas être vide.");
        }

        String originalFilename = file.getOriginalFilename();
        String extension = extraireExtension(originalFilename);
        if (!EXTENSIONS_AUTORISEES.contains(extension)) {
            throw new BadRequestException(
                    "Format de fichier non autorisé. Formats acceptés : PDF, JPEG, PNG.");
        }

        String contentType = file.getContentType();
        if (contentType != null && !CONTENT_TYPES_PAR_EXTENSION.containsValue(contentType.toLowerCase())) {
            throw new BadRequestException(
                    "Type MIME non autorisé (" + contentType + "). Types acceptés : PDF, JPEG, PNG.");
        }

        String storedFilename = "resultat_" + demandeId + "_" + UUID.randomUUID() + "." + extension;

        try {
            Files.createDirectories(examensRootLocation);
            Path targetPath = resoudreCheminSecurise(storedFilename);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            return storedFilename;
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de l'enregistrement du fichier de résultat.", e);
        }
    }

    /**
     * Lit les octets d'un fichier de résultat d'examen précédemment stocké.
     */
    public byte[] lireFichierResultatExamen(String storedFilename) {
        Path filePath = resoudreCheminSecurise(storedFilename);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new RessourceNotFoundException("Fichier de résultat introuvable.");
        }
        try {
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la lecture du fichier de résultat.", e);
        }
    }

    /**
     * Supprime un ancien fichier stocké s'il existe (ignore silencieusement les URL externes).
     */
    public void supprimerFichierSiPresent(String storedFilename) {
        if (storedFilename == null || storedFilename.isBlank()) {
            return;
        }
        try {
            Path filePath = resoudreCheminSecurise(storedFilename);
            Files.deleteIfExists(filePath);
        } catch (IOException | BadRequestException ignored) {
            // Ignorer si le fichier n'existe plus ou correspond à un ancien lien externe
        }
    }

    public String determinerContentType(String storedFilename) {
        String extension = extraireExtension(storedFilename);
        return CONTENT_TYPES_PAR_EXTENSION.getOrDefault(extension, MediaType.APPLICATION_OCTET_STREAM_VALUE);
    }

    public String stockerDocumentMedical(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Le fichier à téléverser est obligatoire et ne peut pas être vide.");
        }

        String extension = extraireExtension(file.getOriginalFilename());
        if (!EXTENSIONS_AUTORISEES.contains(extension)) {
            throw new BadRequestException("Format de fichier non autorisé. Formats acceptés : PDF, JPEG, PNG.");
        }
        String contentType = file.getContentType();
        if (contentType != null && !CONTENT_TYPES_PAR_EXTENSION.containsValue(contentType.toLowerCase())) {
            throw new BadRequestException(
                    "Type MIME non autorisé (" + contentType + "). Types acceptés : PDF, JPEG, PNG.");
        }

        String storedFilename = "document_" + UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(dossiersMedicauxRootLocation);
            Path targetPath = resoudreCheminSecurise(dossiersMedicauxRootLocation, storedFilename);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            return storedFilename;
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de l'enregistrement du document médical.", e);
        }
    }

    public byte[] lireFichierDocumentMedical(String storedFilename) {
        Path filePath = resoudreCheminSecurise(dossiersMedicauxRootLocation, storedFilename);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new RessourceNotFoundException("Document médical introuvable.");
        }
        try {
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la lecture du document médical.", e);
        }
    }

    public void supprimerDocumentMedical(String storedFilename) {
        try {
            Files.deleteIfExists(resoudreCheminSecurise(dossiersMedicauxRootLocation, storedFilename));
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la suppression du document médical.", e);
        }
    }

    public String determinerContentTypeDocumentMedical(String storedFilename) {
        return determinerContentType(storedFilename);
    }

    private Path resoudreCheminSecurise(String filename) {
        return resoudreCheminSecurise(examensRootLocation, filename);
    }

    private Path resoudreCheminSecurise(Path rootLocation, String filename) {
        if (filename == null || filename.isBlank()) {
            throw new BadRequestException("Nom de fichier invalide.");
        }
        Path resolved = rootLocation.resolve(filename).normalize();
        if (!resolved.startsWith(rootLocation)) {
            throw new BadRequestException("Chemin de fichier non autorisé.");
        }
        return resolved;
    }

    private String extraireExtension(String filename) {
        if (filename == null) {
            return "";
        }
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDot + 1).trim().toLowerCase();
    }
}
