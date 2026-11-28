package gest_cabinet_back.repository;

import gest_cabinet_back.model.DemandeExamen;
import gest_cabinet_back.model.StatutExamen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DemandeExamenRepository extends JpaRepository<DemandeExamen, Long> {

    List<DemandeExamen> findByConsultationIdOrderByDateDemandeDesc(Long consultationId);

    List<DemandeExamen> findByConsultationIdAndStatutOrderByDateDemandeDesc(Long consultationId, StatutExamen statut);

    @Query("SELECT d FROM DemandeExamen d WHERE d.consultation.dossierMedical.patient.id = :patientId ORDER BY d.dateDemande DESC")
    List<DemandeExamen> findByPatientId(@Param("patientId") Long patientId);

    @Query("SELECT d FROM DemandeExamen d WHERE d.consultation.rendezVous.medecin.id = :medecinId ORDER BY d.dateDemande DESC")
    List<DemandeExamen> findByMedecinId(@Param("medecinId") Long medecinId);

    @Query("SELECT d FROM DemandeExamen d WHERE d.consultation.rendezVous.medecin.id = :medecinId AND d.statut = :statut ORDER BY d.dateDemande DESC")
    List<DemandeExamen> findByMedecinIdAndStatut(@Param("medecinId") Long medecinId, @Param("statut") StatutExamen statut);

    @Query("SELECT d FROM DemandeExamen d WHERE d.consultation.dossierMedical.patient.id = :patientId AND d.resultat IS NOT NULL AND d.resultat.valide = true ORDER BY d.resultat.dateResultat DESC")
    List<DemandeExamen> findResultatsValidesByPatientId(@Param("patientId") Long patientId);
}
