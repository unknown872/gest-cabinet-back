package gest_cabinet_back.service;

import gest_cabinet_back.dto.ProfileResponseDTO;
import gest_cabinet_back.dto.ProfileUpdateRequestDTO;

public interface ProfileService {
    ProfileResponseDTO getProfile(String email);

    ProfileResponseDTO updateProfile(String email, ProfileUpdateRequestDTO request);

    void changePassword(String email, String currentPassword, String newPassword);
}
