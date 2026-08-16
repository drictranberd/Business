package com.socle.auth.repository;

import com.socle.auth.domain.AppUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByApplicationCodeAndEmailIgnoreCase(String applicationCode, String email);

    List<AppUser> findByApplicationCodeOrderByEmailAsc(String applicationCode);

    long countByApplicationCode(String applicationCode);
}
