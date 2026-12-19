package gest_cabinet_back.repository;

import gest_cabinet_back.model.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {
    Optional<Patient> findByEmail(String email);
    Optional<Patient> findById(Long id);
    boolean existsByNumSecuSocialAndIdNot(String numSecuSocial, Long id);
}
