package gest_cabinet_back.controller;

import gest_cabinet_back.dto.ProfileResponseDTO;
import gest_cabinet_back.dto.ChangePasswordRequestDTO;
import gest_cabinet_back.dto.ProfileUpdateRequestDTO;
import gest_cabinet_back.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ProfileResponseDTO getProfile(
            Authentication authentication) {

        String email = authentication.getName();

        return profileService.getProfile(email);
    }

    @PutMapping
    public ProfileResponseDTO updateProfile(
            Authentication authentication,
            @Valid @RequestBody ProfileUpdateRequestDTO request) {
        return profileService.updateProfile(authentication.getName(), request);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequestDTO request) {
        profileService.changePassword(
                authentication.getName(),
                request.getCurrentPassword(),
                request.getNewPassword());
        return ResponseEntity.noContent().build();
    }
}
