package gest_cabinet_back.repository;

import gest_cabinet_back.model.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByEmail(String email);
    Optional<Utilisateur> findByGoogleSubject(String googleSubject);
    boolean existsByEmail(String email);
    boolean existsByEmailAndIdNot(String email, Long id);
    boolean existsByTelephone(String telephone);
    boolean existsByTelephoneAndIdNot(String telephone, Long id);

}
