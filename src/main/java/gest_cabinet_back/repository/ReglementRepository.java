package gest_cabinet_back.repository;

import gest_cabinet_back.model.Reglement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReglementRepository extends JpaRepository<Reglement, Long> {

    List<Reglement> findByFactureIdOrderByDateReglementDesc(Long factureId);

    List<Reglement> findByFactureConsultationDossierMedicalPatientIdOrderByDateReglementDesc(Long patientId);
}
