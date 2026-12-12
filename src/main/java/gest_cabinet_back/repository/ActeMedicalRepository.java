package gest_cabinet_back.repository;

import gest_cabinet_back.model.ActeMedical;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ActeMedicalRepository extends JpaRepository<ActeMedical, Long> {

    boolean existsByCodeIgnoreCase(String code);

    Optional<ActeMedical> findByCodeIgnoreCase(String code);

    List<ActeMedical> findAllByOrderByLibelleAsc();
}
