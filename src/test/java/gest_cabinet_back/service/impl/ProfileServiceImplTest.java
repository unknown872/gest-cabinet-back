package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.ProfileResponseDTO;
import gest_cabinet_back.dto.ProfileUpdateRequestDTO;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.model.Genre;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Specialite;
import gest_cabinet_back.repository.SpecialiteRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.FichierStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private SpecialiteRepository specialiteRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private FichierStorageService fichierStorageService;

    @InjectMocks
    private ProfileServiceImpl profileService;

    @Test
    void updateProfile_updatesCommonAndDoctorSpecificFields() {
        Medecin medecin = new Medecin();
        medecin.setId(1L);
        medecin.setEmail("doctor@example.com");
        Specialite cardiologie = new Specialite();
        cardiologie.setId(1L);
        cardiologie.setLibelle("Cardiologie");

        ProfileUpdateRequestDTO request = new ProfileUpdateRequestDTO();
        request.setNom("Diallo");
        request.setPrenom("Aminata");
        request.setTelephone("+221770000000");
        request.setGenre(Genre.FEMININ);
        request.setAdresse("Dakar");
        request.setDateNaissance(java.time.LocalDate.of(1985, 4, 12));
        String signatureImage = "data:image/png;base64,ZmFrZQ==";
        String signaturePath = "signature_medecin_1_550e8400-e29b-41d4-a716-446655440000.png";
        request.setSignatureNumerique(signatureImage);
        request.setSpecialiteIds(List.of(1L));

        when(utilisateurRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(medecin));
        when(specialiteRepository.findAllById(List.of(1L))).thenReturn(List.of(cardiologie));
        when(fichierStorageService.stockerSignatureMedecin(1L, signatureImage)).thenReturn(signaturePath);
        when(fichierStorageService.lireSignatureNumerique(signaturePath)).thenReturn(signatureImage);
        when(utilisateurRepository.saveAndFlush(medecin)).thenReturn(medecin);

        ProfileResponseDTO result = profileService.updateProfile("doctor@example.com", request);

        assertEquals("Diallo", result.getNom());
        assertEquals("Aminata", result.getPrenom());
        assertEquals(Genre.FEMININ, result.getGenre());
        assertEquals(signatureImage, result.getSignatureNumerique());
        assertEquals(List.of(1L), result.getSpecialiteIds());
        assertEquals(signaturePath, medecin.getSignatureNumerique());
        verify(utilisateurRepository).saveAndFlush(medecin);
        verify(fichierStorageService).stockerSignatureMedecin(1L, signatureImage);
    }

    @Test
    void updateProfile_rejectsTelephoneAlreadyUsedByAnotherAccount() {
        Patient patient = new Patient();
        patient.setId(5L);
        patient.setEmail("patient@example.com");
        ProfileUpdateRequestDTO request = new ProfileUpdateRequestDTO();
        request.setTelephone(" +221770000000 ");
        when(utilisateurRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(patient));
        when(utilisateurRepository.existsByTelephoneAndIdNot("+221770000000", 5L)).thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> profileService.updateProfile("patient@example.com", request));

        assertEquals(
                "Numéro de téléphone : ce numéro est déjà utilisé par un autre utilisateur.",
                exception.getMessage());
        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    void changePassword_verifiesCurrentPasswordAndStoresEncodedNewPassword() {
        Patient utilisateur = new Patient();
        utilisateur.setEmail("patient@example.com");
        utilisateur.setMotDePasse("old-hash");
        when(utilisateurRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(utilisateur));
        when(passwordEncoder.matches("OldPassword1", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("NewPassword2", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("NewPassword2")).thenReturn("new-hash");

        profileService.changePassword("patient@example.com", "OldPassword1", "NewPassword2");

        assertEquals("new-hash", utilisateur.getMotDePasse());
        verify(utilisateurRepository).save(utilisateur);
    }

    @Test
    void changePassword_rejectsIncorrectCurrentPassword() {
        Patient utilisateur = new Patient();
        utilisateur.setMotDePasse("old-hash");
        when(utilisateurRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(utilisateur));
        when(passwordEncoder.matches("WrongPassword", "old-hash")).thenReturn(false);

        assertThrows(BadRequestException.class, () ->
                profileService.changePassword("patient@example.com", "WrongPassword", "NewPassword2"));

        verify(utilisateurRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void changePassword_rejectsSamePassword() {
        Patient utilisateur = new Patient();
        utilisateur.setMotDePasse("old-hash");
        when(utilisateurRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(utilisateur));
        when(passwordEncoder.matches("SamePassword1", "old-hash")).thenReturn(true);

        assertThrows(BadRequestException.class, () ->
                profileService.changePassword("patient@example.com", "SamePassword1", "SamePassword1"));

        verify(utilisateurRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
    }
}
