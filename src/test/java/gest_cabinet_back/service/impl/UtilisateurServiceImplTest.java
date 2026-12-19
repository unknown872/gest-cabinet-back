package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.exception.ConflictException;
import gest_cabinet_back.dto.UtilisateurModificationRequestDTO;
import gest_cabinet_back.dto.UtilisateurResponseDTO;
import gest_cabinet_back.model.Administrateur;
import gest_cabinet_back.model.Genre;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.model.Secretaire;
import gest_cabinet_back.repository.PatientRepository;
import gest_cabinet_back.repository.SpecialiteRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.FichierStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UtilisateurServiceImplTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private SpecialiteRepository specialiteRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private FichierStorageService fichierStorageService;

    @InjectMocks
    private UtilisateurServiceImpl utilisateurService;

    @Test
    void listerTous_returnsSpecificRoleCodesInsteadOfGenericCode() {
        Patient patient = new Patient();
        patient.setCode("USER-000001");
        patient.setCodePatient("PAT-000001");
        patient.setRole(Role.PATIENT);

        Secretaire secretaire = new Secretaire();
        secretaire.setCode("USER-000002");
        secretaire.setMatricule("SEC-000002");
        secretaire.setRole(Role.SECRETAIRE);

        Medecin medecin = new Medecin();
        medecin.setCode("USER-000003");
        medecin.setCodeMedecin("MED-000003");
        medecin.setRole(Role.MEDECIN);

        Administrateur administrateur = new Administrateur();
        administrateur.setCode("USER-000004");
        administrateur.setCodeAdministrateur("ADM-000004");
        administrateur.setRole(Role.ADMINISTRATEUR);

        when(utilisateurRepository.findAll())
                .thenReturn(List.of(patient, secretaire, medecin, administrateur));

        List<UtilisateurResponseDTO> result = utilisateurService.listerTous();

        assertEquals(
                List.of("PAT-000001", "SEC-000002", "MED-000003", "ADM-000004"),
                result.stream().map(UtilisateurResponseDTO::getCode).toList());
    }

    @Test
    void creer_rejectsTelephoneAlreadyUsedBeforeSaving() {
        UtilisateurRequestDTO request = new UtilisateurRequestDTO();
        request.setRole(Role.PATIENT);
        request.setEmail("patient@example.com");
        request.setTelephone(" +221770000000 ");
        when(utilisateurRepository.existsByEmail("patient@example.com")).thenReturn(false);
        when(utilisateurRepository.existsByTelephone("+221770000000")).thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> utilisateurService.creer(request));

        assertEquals(
                "Numéro de téléphone : ce numéro est déjà utilisé par un autre utilisateur.",
                exception.getMessage());
        verify(utilisateurRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void modifier_rejectsTelephoneUsedByAnotherAccount() {
        UtilisateurRequestDTO request = new UtilisateurRequestDTO();
        request.setTelephone(" +221770000000 ");
        Patient patient = new Patient();
        patient.setId(8L);
        when(utilisateurRepository.findById(8L)).thenReturn(java.util.Optional.of(patient));
        when(utilisateurRepository.existsByTelephoneAndIdNot("+221770000000", 8L)).thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> utilisateurService.modifier(8L, request));

        assertEquals(
                "Numéro de téléphone : ce numéro est déjà utilisé par un autre utilisateur.",
                exception.getMessage());
        verify(utilisateurRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void modifierPourAdministration_updatesPatientAccountDetails() {
        Patient patient = new Patient();
        patient.setId(12L);
        patient.setCode("USER-000012");
        patient.setCodePatient("PAT-000012");
        patient.setEmail("old@example.com");
        UtilisateurModificationRequestDTO request = new UtilisateurModificationRequestDTO();
        request.setNom(" Diallo ");
        request.setPrenom("Aminata");
        request.setEmail("aminata@example.com");
        request.setTelephone("+221770000012");
        request.setGenre(Genre.FEMININ);
        request.setAdresse(" Dakar ");
        request.setDateNaissance(LocalDate.of(1990, 5, 14));
        request.setNumSecuSocial("SEC-123");

        when(utilisateurRepository.findById(12L)).thenReturn(java.util.Optional.of(patient));
        when(utilisateurRepository.saveAndFlush(patient)).thenReturn(patient);

        var result = utilisateurService.modifierPourAdministration(12L, request);

        assertEquals("aminata@example.com", result.getEmail());
        assertEquals("Diallo", result.getNom());
        assertEquals("Aminata", result.getPrenom());
        assertEquals("+221770000012", result.getTelephone());
        assertEquals(Genre.FEMININ, result.getGenre());
        assertEquals("Dakar", result.getAdresse());
        assertEquals(LocalDate.of(1990, 5, 14), result.getDateNaissance());
        assertEquals("SEC-123", result.getNumSecuSocial());
    }
}
