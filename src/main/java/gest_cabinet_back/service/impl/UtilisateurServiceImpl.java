package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.dto.UtilisateurEditionResponseDTO;
import gest_cabinet_back.dto.UtilisateurModificationRequestDTO;
import gest_cabinet_back.dto.UtilisateurResponseDTO;
import gest_cabinet_back.model.Administrateur;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Secretaire;
import gest_cabinet_back.model.Specialite;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.repository.SpecialiteRepository;
import gest_cabinet_back.repository.PatientRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.FichierStorageService;
import gest_cabinet_back.service.UtilisateurService;
import gest_cabinet_back.service.SecureTokenUtils;
import gest_cabinet_back.exception.RessourceNotFoundException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.exception.BadRequestException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional
public class UtilisateurServiceImpl implements UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final PatientRepository patientRepository;
    private final SpecialiteRepository specialiteRepository;
    private final PasswordEncoder passwordEncoder;
    private final FichierStorageService fichierStorageService;

    public UtilisateurServiceImpl(
            UtilisateurRepository utilisateurRepository,
            PatientRepository patientRepository,
            SpecialiteRepository specialiteRepository,
            PasswordEncoder passwordEncoder,
            FichierStorageService fichierStorageService) {
        this.utilisateurRepository = utilisateurRepository;
        this.patientRepository = patientRepository;
        this.specialiteRepository = specialiteRepository;
        this.passwordEncoder = passwordEncoder;
        this.fichierStorageService = fichierStorageService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UtilisateurResponseDTO> listerTous() {
        return utilisateurRepository.findAll().stream()
                .map(this::versDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UtilisateurResponseDTO consulterParId(Long id) {
        return versDto(trouverOuLeverException(id));
    }

    @Override
    @Transactional(readOnly = true)
    public UtilisateurEditionResponseDTO consulterPourModification(Long id) {
        return versEditionDto(trouverOuLeverException(id));
    }


    @Override
    @Transactional
    public UtilisateurResponseDTO creer(UtilisateurRequestDTO dto) {
        if (dto.getRole() == null) {
            throw new BadRequestException("Le rôle de l'utilisateur est obligatoire.");
        }

        String email = dto.getEmail().trim();
        String telephone = dto.getTelephone().trim();
        if (utilisateurRepository.existsByEmail(email)) {
            throw new ConflictException(
                    "Adresse e-mail : cette adresse e-mail est déjà utilisée par un autre utilisateur.");
        }
        if (utilisateurRepository.existsByTelephone(telephone)) {
            throw new ConflictException(
                    "Numéro de téléphone : ce numéro est déjà utilisé par un autre utilisateur.");
        }

        Utilisateur utilisateur = switch (dto.getRole()) {
            case ADMINISTRATEUR -> new Administrateur();

            case MEDECIN -> {
                Medecin medecin = new Medecin();
                if (dto.getSpecialiteIds() != null && !dto.getSpecialiteIds().isEmpty()) {
                    List<Specialite> specialites = specialiteRepository.findAllById(dto.getSpecialiteIds());
                    long requestedCount = dto.getSpecialiteIds().stream().distinct().count();
                    if (specialites.size() != requestedCount) {
                        throw new RessourceNotFoundException("Une ou plusieurs specialites sont introuvables.");
                    }
                    medecin.setSpecialites(specialites);
                }
                yield medecin;
            }

            case SECRETAIRE -> new Secretaire();

            case PATIENT -> {
                Patient patient = new Patient();
                patient.setNumSecuSocial(dto.getNumSecuSocial());
                yield patient;
            }
        };

        // Informations communes
        utilisateur.setNom(dto.getNom());
        utilisateur.setPrenom(dto.getPrenom());
        utilisateur.setEmail(email);
        String initialPassword = dto.getMotDePasse();
        if (initialPassword == null || initialPassword.isBlank()) {
            initialPassword = SecureTokenUtils.generateToken();
        }
        utilisateur.setMotDePasse(passwordEncoder.encode(initialPassword));
        utilisateur.setTelephone(telephone);
        utilisateur.setRole(dto.getRole());
        utilisateur.setActif(true);

        utilisateur.setGenre(dto.getGenre());
        utilisateur.setAdresse(dto.getAdresse());
        utilisateur.setDateNaissance(dto.getDateNaissance());

        // Première sauvegarde pour récupérer l'identifiant
        utilisateur = utilisateurRepository.saveAndFlush(utilisateur);
        String signatureEnregistree = null;
        if (utilisateur instanceof Medecin medecin && dto.getSignatureNumerique() != null
                && !dto.getSignatureNumerique().isBlank()) {
            String signatureDemandee = dto.getSignatureNumerique().trim();
            if (signatureDemandee.startsWith("data:image/png;base64,")) {
                signatureEnregistree = fichierStorageService.stockerSignatureMedecin(
                        medecin.getId(), signatureDemandee);
                medecin.setSignatureNumerique(signatureEnregistree);
            } else if (signatureDemandee.length() <= 255) {
                medecin.setSignatureNumerique(signatureDemandee);
            } else {
                throw new BadRequestException("La signature doit être fournie au format PNG.");
            }
        }

        // Génération du code général
        utilisateur.setCode(
                String.format("USER-%06d", utilisateur.getId())
        );

        // Génération du code spécifique
        switch (utilisateur) {
            case Medecin medecin ->
                    medecin.setCodeMedecin(String.format("MED-%06d", utilisateur.getId()));

            case Secretaire secretaire ->
                    secretaire.setMatricule(String.format("SEC-%06d", utilisateur.getId()));

            case Patient patient ->
                    patient.setCodePatient(String.format("PAT-%06d", utilisateur.getId()));

            case Administrateur administrateur ->
                    administrateur.setCodeAdministrateur(String.format("ADM-%06d", utilisateur.getId()));

            default -> throw new IllegalStateException("Type utilisateur inconnu");
        }

        // Sauvegarde des modifications
        try {
            utilisateur = utilisateurRepository.save(utilisateur);
        } catch (RuntimeException exception) {
            fichierStorageService.supprimerSignatureNumerique(signatureEnregistree);
            throw exception;
        }

        return versDto(utilisateur);
    }


    @Override
    public UtilisateurResponseDTO modifier(Long id, UtilisateurRequestDTO dto) {
        Utilisateur utilisateur = trouverOuLeverException(id);
        String telephone = dto.getTelephone().trim();
        if (utilisateurRepository.existsByTelephoneAndIdNot(telephone, id)) {
            throw new ConflictException(
                    "Numéro de téléphone : ce numéro est déjà utilisé par un autre utilisateur.");
        }

        utilisateur.setNom(dto.getNom());
        utilisateur.setPrenom(dto.getPrenom());
        utilisateur.setTelephone(telephone);

        return versDto(utilisateurRepository.save(utilisateur));
    }

    @Override
    @Transactional
    public UtilisateurEditionResponseDTO modifierPourAdministration(
            Long id, UtilisateurModificationRequestDTO dto) {
        Utilisateur utilisateur = trouverOuLeverException(id);
        String email = dto.getEmail().trim();
        if (utilisateurRepository.existsByEmailAndIdNot(email, id)) {
            throw new ConflictException(
                    "Adresse e-mail : cette adresse e-mail est déjà utilisée par un autre utilisateur.");
        }
        String telephone = dto.getTelephone().trim();
        if (utilisateurRepository.existsByTelephoneAndIdNot(telephone, id)) {
            throw new ConflictException(
                    "Numéro de téléphone : ce numéro est déjà utilisé par un autre utilisateur.");
        }

        utilisateur.setNom(dto.getNom().trim());
        utilisateur.setPrenom(dto.getPrenom().trim());
        utilisateur.setEmail(email);
        utilisateur.setTelephone(telephone);
        utilisateur.setGenre(dto.getGenre());
        utilisateur.setAdresse(dto.getAdresse().trim());
        utilisateur.setDateNaissance(dto.getDateNaissance());

        if (utilisateur instanceof Patient patient) {
            String numSecuSocial = emptyToNull(dto.getNumSecuSocial());
            if (numSecuSocial != null
                    && patientRepository.existsByNumSecuSocialAndIdNot(numSecuSocial, id)) {
                throw new ConflictException(
                        "Numéro de sécurité sociale : ce numéro est déjà associé à un autre patient.");
            }
            patient.setNumSecuSocial(numSecuSocial);
        } else if (utilisateur instanceof Medecin medecin) {
            List<Long> ids = dto.getSpecialiteIds() == null ? List.of() : dto.getSpecialiteIds();
            List<Specialite> specialites = specialiteRepository.findAllById(ids);
            long uniqueRequestedIds = ids.stream().distinct().count();
            if (specialites.size() != uniqueRequestedIds) {
                throw new RessourceNotFoundException("Une ou plusieurs spécialités sont introuvables.");
            }
            medecin.setSpecialites(specialites);
        }

        return versEditionDto(utilisateurRepository.saveAndFlush(utilisateur));
    }

    @Override
    public void desactiver(Long id) {
        Utilisateur utilisateur = trouverOuLeverException(id);
        utilisateur.setActif(false);
        utilisateurRepository.save(utilisateur);
    }

    @Override
    public UtilisateurResponseDTO reactiver(Long id) {
        Utilisateur utilisateur = trouverOuLeverException(id);
        utilisateur.setActif(true);
        return versDto(utilisateurRepository.save(utilisateur));
    }

    private Utilisateur trouverOuLeverException(Long id) {
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> new RessourceNotFoundException("Utilisateur introuvable : " + id));
    }

    private UtilisateurResponseDTO versDto(Utilisateur u) {
        return new UtilisateurResponseDTO(
                u.getId(), codeSpecifique(u), u.getNom(), u.getPrenom(), u.getEmail(),
                u.getTelephone(), u.isActif(), u.getRole()
        );
    }

    private UtilisateurEditionResponseDTO versEditionDto(Utilisateur utilisateur) {
        String numSecuSocial = utilisateur instanceof Patient patient
                ? patient.getNumSecuSocial()
                : null;
        List<Long> specialiteIds = utilisateur instanceof Medecin medecin
                ? medecin.getSpecialites().stream().map(Specialite::getId).toList()
                : List.of();
        return new UtilisateurEditionResponseDTO(
                utilisateur.getId(),
                codeSpecifique(utilisateur),
                utilisateur.getNom(),
                utilisateur.getPrenom(),
                utilisateur.getEmail(),
                utilisateur.getTelephone(),
                utilisateur.isActif(),
                utilisateur.getRole(),
                utilisateur.getGenre(),
                utilisateur.getAdresse(),
                utilisateur.getDateNaissance(),
                numSecuSocial,
                specialiteIds
        );
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String codeSpecifique(Utilisateur utilisateur) {
        return switch (utilisateur) {
            case Patient patient -> codeOuDefaut(patient.getCodePatient(), patient);
            case Secretaire secretaire -> codeOuDefaut(secretaire.getMatricule(), secretaire);
            case Medecin medecin -> codeOuDefaut(medecin.getCodeMedecin(), medecin);
            case Administrateur administrateur -> codeOuDefaut(administrateur.getCodeAdministrateur(), administrateur);
            default -> utilisateur.getCode();
        };
    }

    private String codeOuDefaut(String codeSpecifique, Utilisateur utilisateur) {
        return codeSpecifique != null ? codeSpecifique : utilisateur.getCode();
    }

}
