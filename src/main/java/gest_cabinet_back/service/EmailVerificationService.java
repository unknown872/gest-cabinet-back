package gest_cabinet_back.service;

import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.dto.UtilisateurResponseDTO;

public interface EmailVerificationService {

    UtilisateurResponseDTO register(UtilisateurRequestDTO dto);

    void resend(String email);

    void resendActivation(String email);

    void confirm(String token);

    void confirm(String token, String newPassword);
}
