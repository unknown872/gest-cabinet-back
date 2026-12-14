package gest_cabinet_back.repository;

import gest_cabinet_back.model.DocumentMedical;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentMedicalRepository extends JpaRepository<DocumentMedical, Long> {

    List<DocumentMedical> findByDossierMedicalIdOrderByDateTeleversementDesc(Long dossierMedicalId);

    Optional<DocumentMedical> findByIdAndDossierMedicalId(Long id, Long dossierMedicalId);
}
