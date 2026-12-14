package gest_cabinet_back.controller;

import gest_cabinet_back.model.Genre;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientDirectoryControllerTest {

    @Mock
    private PatientRepository patientRepository;

    @InjectMocks
    private PatientDirectoryController patientDirectoryController;

    @Test
    void listerPatientsPourSecretaire_retourneLesCoordonneesTrieesParNom() {
        Patient awa = patient(2L, "Ndiaye", "Awa");
        Patient ali = patient(1L, "Diallo", "Ali");
        when(patientRepository.findAll()).thenReturn(List.of(awa, ali));

        var result = patientDirectoryController.listerPatientsPourSecretaire();

        assertEquals(2, result.size());
        assertEquals("Diallo", result.get(0).nom());
        assertEquals("Ali", result.get(0).prenom());
        assertEquals(Genre.MASCULIN, result.get(0).genre());
        assertEquals(LocalDate.of(1990, 1, 2), result.get(0).dateNaissance());
        assertEquals("770000001", result.get(0).telephone());
        assertEquals("ali@example.com", result.get(0).email());
        assertEquals("Ndiaye", result.get(1).nom());
        verify(patientRepository).findAll();
    }

    private Patient patient(Long id, String nom, String prenom) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setCodePatient("PAT-" + id);
        patient.setNom(nom);
        patient.setPrenom(prenom);
        patient.setGenre(Genre.MASCULIN);
        patient.setDateNaissance(LocalDate.of(1990, 1, 2));
        patient.setTelephone("770000001");
        patient.setEmail("ali@example.com");
        patient.setActif(true);
        return patient;
    }
}
