package gest_cabinet_back.repository;

import gest_cabinet_back.model.Facture;
import gest_cabinet_back.model.StatutFacture;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FactureRepository extends JpaRepository<Facture, Long> {

    Optional<Facture> findByConsultationId(Long consultationId);

    boolean existsByConsultationId(Long consultationId);

    boolean existsByNumeroFacture(String numeroFacture);

    List<Facture> findAllByOrderByDateEmissionDesc();

    List<Facture> findByStatutOrderByDateEmissionDesc(StatutFacture statut);

    List<Facture> findByConsultationDossierMedicalPatientIdOrderByDateEmissionDesc(Long patientId);

    List<Facture> findByConsultationDossierMedicalPatientIdAndStatutOrderByDateEmissionDesc(
            Long patientId, StatutFacture statut);

    List<Facture> findByConsultationRendezVousMedecinIdOrderByDateEmissionDesc(Long medecinId);

    List<Facture> findByConsultationRendezVousMedecinIdAndStatutOrderByDateEmissionDesc(
            Long medecinId, StatutFacture statut);
}
