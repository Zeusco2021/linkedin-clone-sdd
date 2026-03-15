package com.linkedinclone.company.repository;

import com.linkedinclone.company.domain.model.Company;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    @Query("""
        SELECT c FROM Company c
        WHERE (:industry IS NULL OR LOWER(c.industry) LIKE LOWER(CONCAT('%', :industry, '%')))
        ORDER BY c.name ASC
    """)
    Page<Company> findByIndustry(@Param("industry") String industry, Pageable pageable);
}
