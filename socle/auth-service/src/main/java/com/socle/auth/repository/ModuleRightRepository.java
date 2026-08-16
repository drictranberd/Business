package com.socle.auth.repository;

import com.socle.auth.domain.ModuleRight;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ModuleRightRepository extends JpaRepository<ModuleRight, Long> {

    @Query("""
        select r from ModuleRight r
        where r.module.application.code = :applicationCode
          and r.id in :ids
        """)
    List<ModuleRight> findForApplication(@Param("applicationCode") String applicationCode,
                                         @Param("ids") List<Long> ids);
}
