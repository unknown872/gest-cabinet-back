package gest_cabinet_back.repository;

import gest_cabinet_back.model.ResultatExamen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResultatExamenRepository extends JpaRepository<ResultatExamen, Long> {

    Optional<ResultatExamen> findByDemandeExamenId(Long demandeExamenId);

    boolean existsByDemandeExamenId(Long demandeExamenId);
}
