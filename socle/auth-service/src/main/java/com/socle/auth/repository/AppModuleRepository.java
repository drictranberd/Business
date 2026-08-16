package com.socle.auth.repository;

import com.socle.auth.domain.AppModule;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppModuleRepository extends JpaRepository<AppModule, Long> {

    List<AppModule> findByApplicationCodeOrderByPositionAscLibelleAsc(String applicationCode);

    Optional<AppModule> findByApplicationCodeAndCode(String applicationCode, String code);
}
