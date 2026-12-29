package gest_cabinet_back.repository;

import gest_cabinet_back.model.EmailVerificationToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    Optional<EmailVerificationToken> findByUtilisateur_Id(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select verificationToken from EmailVerificationToken verificationToken "
            + "where verificationToken.tokenHash = :tokenHash")
    Optional<EmailVerificationToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
