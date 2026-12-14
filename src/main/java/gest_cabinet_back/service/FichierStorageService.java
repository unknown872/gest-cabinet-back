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
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FichierStorageService {

    private static final Set<String> EXTENSIONS_AUTORISEES = Set.of("pdf", "jpg", "jpeg", "png");
    private static final Map<String, String> CONTENT_TYPES_PAR_EXTENSION = Map.of(
            "pdf", MediaType.APPLICATION_PDF_VALUE,
            "jpg", MediaType.IMAGE_JPEG_VALUE,
            "jpeg", MediaType.IMAGE_JPEG_VALUE,
            "png", MediaType.IMAGE_PNG_VALUE
    );

    private final Path examensRootLocation;
    private final Path dossiersMedicauxRootLocation;

    public FichierStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.examensRootLocation = Paths.get(uploadDir, "examens").toAbsolutePath().normalize();
        this.dossiersMedicauxRootLocation = Paths.get(uploadDir, "dossiers-medicaux")
                .toAbsolutePath().normalize();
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
