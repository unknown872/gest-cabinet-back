package gest_cabinet_back.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import gest_cabinet_back.dto.GoogleAuthRequestDTO;
import gest_cabinet_back.dto.GoogleAuthResultDTO;
import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.security.CustomUserDetails;
import gest_cabinet_back.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

@Service
public class GoogleAuthService {
    private final String googleClientId;
    private final GoogleIdTokenVerifier tokenVerifier;
    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurService utilisateurService;
    private final JwtUtil jwtUtil;

    public GoogleAuthService(
            @Value("${app.google.client-id:}") String googleClientId,
            UtilisateurRepository utilisateurRepository,
            UtilisateurService utilisateurService,
            JwtUtil jwtUtil) {
        this.googleClientId = googleClientId;
        this.utilisateurRepository = utilisateurRepository;
        this.utilisateurService = utilisateurService;
        this.jwtUtil = jwtUtil;
        this.tokenVerifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(googleClientId))
                .build();
    }

    @Transactional
    public GoogleAuthResultDTO authenticate(GoogleAuthRequestDTO request) {
        if (googleClientId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La connexion Google n'est pas encore configurée.");
        }

        GoogleIdToken.Payload claims = verify(request.getCredential());
        String email = claims.getEmail();
        String googleSubject = claims.getSubject();
        if (email == null || email.isBlank() || googleSubject == null || googleSubject.isBlank()
                || !Boolean.TRUE.equals(claims.getEmailVerified())) {
            throw new BadCredentialsException(
                    "Le compte Google doit avoir une adresse e-mail vérifiée.");
        }

        Utilisateur utilisateur = utilisateurRepository.findByGoogleSubject(googleSubject)
                .orElseGet(() -> utilisateurRepository.findByEmail(email).orElse(null));

        if (utilisateur != null) {
            if (!utilisateur.isActif()) {
                throw new BadCredentialsException("Ce compte n'est pas encore actif.");
            }
            if (utilisateur.getGoogleSubject() != null
                    && !utilisateur.getGoogleSubject().equals(googleSubject)) {
                throw new BadCredentialsException(
                        "Ce compte est déjà associé à un autre compte Google.");
            }
            utilisateur.setGoogleSubject(googleSubject);
            utilisateurRepository.save(utilisateur);
            return authenticatedResult(utilisateur);
        }

        if (!request.hasProfileDetails()) {
            return new GoogleAuthResultDTO(
                    true,
                    email,
                    claim(claims, "family_name"),
                    claim(claims, "given_name"),
                    null,
                    null);
        }
        if (!request.hasCompleteProfile()) {
            throw new BadRequestException("Veuillez renseigner tous les champs du profil.");
        }

        UtilisateurRequestDTO profile = new UtilisateurRequestDTO();
        profile.setNom(request.getNom().trim());
        profile.setPrenom(request.getPrenom().trim());
        profile.setEmail(email);
        profile.setTelephone(request.getTelephone().trim());
        profile.setGenre(request.getGenre());
        profile.setAdresse(request.getAdresse().trim());
        profile.setDateNaissance(request.getDateNaissance());
        profile.setRole(Role.PATIENT);
        utilisateurService.creer(profile);

        utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException(
                        "Google patient account could not be loaded."));
        utilisateur.setGoogleSubject(googleSubject);
        utilisateur = utilisateurRepository.save(utilisateur);
        return authenticatedResult(utilisateur);
    }

    private GoogleIdToken.Payload verify(String credential) {
        try {
            GoogleIdToken token = tokenVerifier.verify(credential);
            if (token == null) {
                throw new BadCredentialsException("Le jeton Google est invalide ou expiré.");
            }
            return token.getPayload();
        } catch (GeneralSecurityException | IOException exception) {
            throw new BadCredentialsException(
                    "Impossible de vérifier le compte Google.", exception);
        }
    }

    private GoogleAuthResultDTO authenticatedResult(Utilisateur utilisateur) {
        String jwt = jwtUtil.generateToken(new CustomUserDetails(utilisateur));
        return new GoogleAuthResultDTO(
                false,
                utilisateur.getEmail(),
                utilisateur.getNom(),
                utilisateur.getPrenom(),
                jwt,
                utilisateur.getRole());
    }

    private String claim(GoogleIdToken.Payload claims, String key) {
        Object value = claims.get(key);
        return value instanceof String text ? text : "";
    }
}
