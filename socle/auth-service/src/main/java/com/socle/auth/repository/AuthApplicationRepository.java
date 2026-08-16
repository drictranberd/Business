package com.socle.auth.repository;

import com.socle.auth.domain.AuthApplication;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthApplicationRepository extends JpaRepository<AuthApplication, Long> {

    Optional<AuthApplication> findByCode(String code);

    boolean existsByCode(String code);
}
