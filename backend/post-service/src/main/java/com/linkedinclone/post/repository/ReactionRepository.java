package com.linkedinclone.post.repository;

import com.linkedinclone.post.domain.model.Reaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReactionRepository extends JpaRepository<Reaction, Long> {

    Optional<Reaction> findByPostIdAndUserId(Long postId, Long userId);

    long countByPostId(Long postId);
}
