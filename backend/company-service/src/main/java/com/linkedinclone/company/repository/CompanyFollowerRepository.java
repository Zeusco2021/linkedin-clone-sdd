package com.linkedinclone.company.repository;

import com.linkedinclone.company.domain.model.CompanyFollower;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompanyFollowerRepository extends JpaRepository<CompanyFollower, Long> {

    Optional<CompanyFollower> findByCompanyIdAndUserId(Long companyId, Long userId);

    Page<CompanyFollower> findByCompanyId(Long companyId, Pageable pageable);

    long countByCompanyId(Long companyId);
}
