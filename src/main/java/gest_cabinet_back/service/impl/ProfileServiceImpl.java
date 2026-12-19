package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.ProfileResponseDTO;
import gest_cabinet_back.dto.ProfileUpdateRequestDTO;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Specialite;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.repository.SpecialiteRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.FichierStorageService;
import gest_cabinet_back.service.ProfileService;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class ProfileServiceImpl implements ProfileService {

    private final UtilisateurRepository utilisateurRepository;
    private final SpecialiteRepository specialiteRepository;
    private final PasswordEncoder passwordEncoder;
    private final FichierStorageService fichierStorageService;

    public ProfileServiceImpl(
            UtilisateurRepository utilisateurRepository,
            SpecialiteRepository specialiteRepository,
            PasswordEncoder passwordEncoder,
            FichierStorageService fichierStorageService) {
        this.utilisateurRepository = utilisateurRepository;
        this.specialiteRepository = specialiteRepository;
        this.passwordEncoder = passwordEncoder;
        this.fichierStorageService = fichierStorageService;
    }

    @Override
    public ProfileResponseDTO getProfile(String email) {

        Utilisateur utilisateur = utilisateurRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new RessourceNotFoundException("Utilisateur introuvable."));

        return versDto(utilisateur);
    }

    @Override
    @Transactional
    public ProfileResponseDTO updateProfile(String email, ProfileUpdateRequestDTO request) {
        Utilisateur utilisateur = utilisateurRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new RessourceNotFoundException("Utilisateur introuvable."));

        String telephone = request.getTelephone().trim();
        if (utilisateurRepository.existsByTelephoneAndIdNot(telephone, utilisateur.getId())) {
            throw new ConflictException(
                    "Numéro de téléphone : ce numéro est déjà utilisé par un autre utilisateur.");
        }

        utilisateur.setNom(request.getNom().trim());
        utilisateur.setPrenom(request.getPrenom().trim());
        utilisateur.setTelephone(telephone);
        utilisateur.setGenre(request.getGenre());
        utilisateur.setAdresse(request.getAdresse().trim());
        utilisateur.setDateNaissance(request.getDateNaissance());

        if (utilisateur instanceof Patient patient) {
            patient.setNumSecuSocial(emptyToNull(request.getNumSecuSocial()));
        } else if (utilisateur instanceof Medecin medecin) {
            String ancienneSignature = medecin.getSignatureNumerique();
            String signatureDemandee = emptyToNull(request.getSignatureNumerique());
            boolean nouvelleSignatureFichier = signatureDemandee != null
                    && signatureDemandee.startsWith("data:image/png;base64,");
            String nouvelleSignature = preparerSignature(medecin, signatureDemandee);
            medecin.setSignatureNumerique(nouvelleSignature);
            List<Long> ids = request.getSpecialiteIds() == null ? List.of() : request.getSpecialiteIds();
            List<Specialite> specialites = specialiteRepository.findAllById(ids);
            long uniqueRequestedIds = ids.stream().distinct().count();
            if (specialites.size() != uniqueRequestedIds) {
                if (nouvelleSignatureFichier) {
                    fichierStorageService.supprimerSignatureNumerique(nouvelleSignature);
                }
                throw new RessourceNotFoundException("Une ou plusieurs spécialités sont introuvables.");
            }
            medecin.setSpecialites(specialites);

            Utilisateur saved;
            try {
                saved = utilisateurRepository.saveAndFlush(utilisateur);
            } catch (RuntimeException exception) {
                if (nouvelleSignatureFichier) {
                    fichierStorageService.supprimerSignatureNumerique(nouvelleSignature);
                }
                throw exception;
            }
            if (!Objects.equals(ancienneSignature, nouvelleSignature)) {
                fichierStorageService.supprimerSignatureNumerique(ancienneSignature);
            }
            return versDto(saved);
        }

        return versDto(utilisateurRepository.save(utilisateur));
    }

    @Override
    @Transactional
    public void changePassword(String email, String currentPassword, String newPassword) {
        Utilisateur utilisateur = utilisateurRepository
                .findByEmail(email)
                .orElseThrow(() ->
                        new RessourceNotFoundException("Utilisateur introuvable."));

        if (!passwordEncoder.matches(currentPassword, utilisateur.getMotDePasse())) {
            throw new BadRequestException("Le mot de passe actuel est incorrect.");
        }
        if (passwordEncoder.matches(newPassword, utilisateur.getMotDePasse())) {
            throw new BadRequestException("Le nouveau mot de passe doit être différent de l’ancien.");
        }

        utilisateur.setMotDePasse(passwordEncoder.encode(newPassword));
        utilisateurRepository.save(utilisateur);
    }

    private ProfileResponseDTO versDto(Utilisateur utilisateur) {
        String numSecuSocial = utilisateur instanceof Patient patient
                ? patient.getNumSecuSocial()
                : null;
        String signatureNumerique = utilisateur instanceof Medecin medecin
                ? fichierStorageService.lireSignatureNumerique(medecin.getSignatureNumerique())
                : null;
        List<Long> specialiteIds = utilisateur instanceof Medecin medecin
                ? medecin.getSpecialites().stream().map(Specialite::getId).toList()
                : List.of();

        return new ProfileResponseDTO(
                utilisateur.getNom(),
                utilisateur.getPrenom(),
                utilisateur.getEmail(),
                utilisateur.getRole(),
                utilisateur.getTelephone(),
                utilisateur.getGenre(),
                utilisateur.getAdresse(),
                utilisateur.getDateNaissance(),
                numSecuSocial,
                signatureNumerique,
                specialiteIds);
    }

    private String preparerSignature(Medecin medecin, String signature) {
        if (signature == null) {
            return null;
        }
        if (signature.startsWith("data:image/png;base64,")) {
            return fichierStorageService.stockerSignatureMedecin(medecin.getId(), signature);
        }
        if (signature.length() > 255) {
            throw new BadRequestException("La signature doit être fournie au format PNG.");
        }
        return signature;
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
