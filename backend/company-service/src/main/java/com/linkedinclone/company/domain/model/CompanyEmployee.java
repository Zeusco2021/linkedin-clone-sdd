package com.linkedinclone.company.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "company_employees")
@Getter @Setter @Builder
@NoArgsConstructor @AllArgsConstructor
public class CompanyEmployee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    private String role;

    @Column(nullable = false)
    @Builder.Default
    private boolean verified = false;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @PrePersist
    void prePersist() {
        this.joinedAt = Instant.now();
    }
}
