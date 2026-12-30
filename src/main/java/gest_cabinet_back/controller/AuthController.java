package gest_cabinet_back.controller;

import gest_cabinet_back.dto.LoginRequestDTO;
import gest_cabinet_back.dto.GoogleAuthRequestDTO;
import gest_cabinet_back.dto.EmailVerificationConfirmDTO;
import gest_cabinet_back.dto.EmailVerificationRequestDTO;
import gest_cabinet_back.dto.PasswordResetConfirmDTO;
import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.dto.UtilisateurResponseDTO;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.service.AuthService;
import gest_cabinet_back.service.GoogleAuthService;
import gest_cabinet_back.service.EmailVerificationService;
import gest_cabinet_back.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;
    private final GoogleAuthService googleAuthService;

    public AuthController(
            AuthService authService,
            EmailVerificationService emailVerificationService,
            PasswordResetService passwordResetService,
            GoogleAuthService googleAuthService) {
        this.authService = authService;
        this.emailVerificationService = emailVerificationService;
        this.passwordResetService = passwordResetService;
        this.googleAuthService = googleAuthService;
    }

    //POST /api/auth/login
    @PostMapping("/register")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public UtilisateurResponseDTO register(@Valid @RequestBody UtilisateurRequestDTO dto) {
        if (dto.getMotDePasse() == null || dto.getMotDePasse().isBlank()) {
            throw new BadRequestException("Le mot de passe est obligatoire.");
        }
        dto.setRole(Role.PATIENT);
        return emailVerificationService.register(dto);
    }

    //POST /api/auth/login
    @PostMapping("/login")
    public ResponseEntity<gest_cabinet_back.dto.LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO dto) {
        return ResponseEntity.ok(authService.login(dto));
    }

    @PostMapping("/google")
    public ResponseEntity<gest_cabinet_back.dto.GoogleAuthResultDTO> google(
            @Valid @RequestBody GoogleAuthRequestDTO dto) {
        return ResponseEntity.ok(googleAuthService.authenticate(dto));
    }

    @PostMapping("/email-verification/resend")
    public ResponseEntity<Void> resendEmailVerification(
            @Valid @RequestBody EmailVerificationRequestDTO dto) {
        emailVerificationService.resend(dto.getEmail());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/email-verification/confirm")
    public ResponseEntity<Void> confirmEmailVerification(
            @Valid @RequestBody EmailVerificationConfirmDTO dto) {
        emailVerificationService.confirm(dto.getToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/activation/request")
    public ResponseEntity<Void> requestAccountActivation(
            @Valid @RequestBody EmailVerificationRequestDTO dto) {
        emailVerificationService.resendActivation(dto.getEmail());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/activation/confirm")
    public ResponseEntity<Void> confirmAccountActivation(
            @Valid @RequestBody PasswordResetConfirmDTO dto) {
        emailVerificationService.confirm(dto.getToken(), dto.getNewPassword());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<Void> requestPasswordReset(
            @Valid @RequestBody gest_cabinet_back.dto.PasswordResetRequestDTO dto) {
        passwordResetService.requestPasswordReset(dto.getEmail());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Void> confirmPasswordReset(
            @Valid @RequestBody gest_cabinet_back.dto.PasswordResetConfirmDTO dto) {
        passwordResetService.resetPassword(dto.getToken(), dto.getNewPassword());
        return ResponseEntity.noContent().build();
    }

    // POST /api/auth/logout
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }




}
