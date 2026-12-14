package gest_cabinet_back.repository;

import gest_cabinet_back.model.LigneFacture;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LigneFactureRepository extends JpaRepository<LigneFacture, Long> {

    boolean existsByActeMedicalId(Long acteMedicalId);

    List<LigneFacture> findByFactureIdOrderByIdAsc(Long factureId);
}
