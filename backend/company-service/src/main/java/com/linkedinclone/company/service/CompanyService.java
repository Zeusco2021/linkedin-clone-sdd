package com.linkedinclone.company.service;

import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.company.domain.model.*;
import com.linkedinclone.company.repository.CompanyFollowerRepository;
import com.linkedinclone.company.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository         companyRepository;
    private final CompanyFollowerRepository followerRepository;
    private final OutboxEventPublisher      outboxEventPublisher;

    @Transactional(readOnly = true)
    public Company getCompany(Long id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada id=" + id));
    }

    @Transactional(readOnly = true)
    public Page<Company> searchCompanies(String industry, Pageable pageable) {
        return companyRepository.findByIndustry(industry, pageable);
    }

    @Transactional
    public Company createCompany(Company company) {
        company = companyRepository.save(company);
        outboxEventPublisher.publish("Company", company.getId().toString(),
                KafkaTopics.COMPANY_CREATED,
                Map.of("companyId", company.getId(), "name", company.getName()));
        return company;
    }

    @Transactional
    public Company updateCompany(Long id, Long userId, Company updates) {
        Company company = getCompany(id);
        if (!company.getOwnerId().equals(userId)) {
            throw new BusinessException("Sin permiso para editar esta empresa", "FORBIDDEN", HttpStatus.FORBIDDEN);
        }
        company.setName(updates.getName());
        company.setDescription(updates.getDescription());
        company.setIndustry(updates.getIndustry());
        company.setWebsiteUrl(updates.getWebsiteUrl());
        company.setLocation(updates.getLocation());
        company = companyRepository.save(company);
        outboxEventPublisher.publish("Company", company.getId().toString(),
                KafkaTopics.COMPANY_UPDATED,
                Map.of("companyId", company.getId()));
        return company;
    }

    @Transactional
    public void followCompany(Long companyId, Long userId) {
        if (followerRepository.findByCompanyIdAndUserId(companyId, userId).isPresent()) {
            throw new BusinessException("Ya sigues esta empresa", "ALREADY_FOLLOWING", HttpStatus.CONFLICT);
        }
        Company company = getCompany(companyId);
        CompanyFollower follower = CompanyFollower.builder()
                .company(company).userId(userId).build();
        followerRepository.save(follower);
    }

    @Transactional
    public void unfollowCompany(Long companyId, Long userId) {
        CompanyFollower follower = followerRepository.findByCompanyIdAndUserId(companyId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("No sigues esta empresa"));
        followerRepository.delete(follower);
    }

    @Transactional(readOnly = true)
    public Page<CompanyFollower> getFollowers(Long companyId, Pageable pageable) {
        return followerRepository.findByCompanyId(companyId, pageable);
    }

    @Transactional
    public void addEmployee(Long companyId, Long userId, Long targetUserId, String role) {
        Company company = getCompany(companyId);
        if (!company.getOwnerId().equals(userId)) {
            throw new BusinessException("Sin permiso", "FORBIDDEN", HttpStatus.FORBIDDEN);
        }
        CompanyEmployee employee = CompanyEmployee.builder()
                .company(company).userId(targetUserId).role(role).verified(true).build();
        company.getEmployees().add(employee);
        companyRepository.save(company);
    }
}
