package com.linkedinclone.post.repository;

import com.linkedinclone.post.domain.model.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    /** Posts activos de un autor, ordenados por fecha descendente. */
    @Query("SELECT p FROM Post p WHERE p.authorId = :authorId AND p.deletedAt IS NULL ORDER BY p.createdAt DESC")
    Page<Post> findActiveByAuthorId(@Param("authorId") Long authorId, Pageable pageable);

    /** Posts activos de una lista de autores (para feed). */
    @Query("SELECT p FROM Post p WHERE p.authorId IN :authorIds AND p.deletedAt IS NULL ORDER BY p.createdAt DESC")
    Page<Post> findActiveByAuthorIds(@Param("authorIds") List<Long> authorIds, Pageable pageable);

    /** Post activo por ID. */
    @Query("SELECT p FROM Post p WHERE p.id = :id AND p.deletedAt IS NULL")
    Optional<Post> findActiveById(@Param("id") Long id);

    /** Posts trending: más reacciones en las últimas 24h. */
    @Query("""
        SELECT p FROM Post p
        JOIN p.reactions r
        WHERE p.deletedAt IS NULL AND r.createdAt >= :since
        GROUP BY p.id
        ORDER BY COUNT(r.id) DESC
    """)
    Page<Post> findTrending(@Param("since") Instant since, Pageable pageable);
}
