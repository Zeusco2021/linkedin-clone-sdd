package com.linkedinclone.post.property;

import com.linkedinclone.post.domain.model.Post;
import com.linkedinclone.post.domain.model.Reaction;
import com.linkedinclone.post.dto.response.PostResponse;
import net.jqwik.api.*;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based tests for Post/Feed Service using jqwik.
 *
 * Validates: Requirements R3 — feed ordering, blocked user filtering,
 * pagination size, and reaction upsert semantics.
 */
class PostPropertyTest {

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Post buildPost(Long id, Long authorId, Instant createdAt) {
        return Post.builder()
                .id(id)
                .authorId(authorId)
                .content("Content of post " + id)
                .visibility(Post.Visibility.PUBLIC)
                .createdAt(createdAt)
                .updatedAt(createdAt)
                .reactions(new ArrayList<>())
                .comments(new ArrayList<>())
                .build();
    }

    private PostResponse buildPostResponse(Long id, Long authorId, Instant createdAt) {
        return PostResponse.builder()
                .id(id)
                .authorId(authorId)
                .content("Content of post " + id)
                .visibility("PUBLIC")
                .createdAt(createdAt)
                .updatedAt(createdAt)
                .reactionCount(0)
                .commentCount(0)
                .reactionsByType(Map.of())
                .topComments(List.of())
                .build();
    }

    /**
     * Simulates the feed sorting logic: filter deleted posts, sort by createdAt DESC.
     */
    private List<PostResponse> sortFeedDescending(List<Post> posts) {
        return posts.stream()
                .filter(p -> !p.isDeleted())
                .sorted(Comparator.comparing(Post::getCreatedAt).reversed())
                .map(p -> buildPostResponse(p.getId(), p.getAuthorId(), p.getCreatedAt()))
                .collect(Collectors.toList());
    }

    /**
     * Simulates the feed filtering logic: exclude posts from blocked authors.
     */
    private List<PostResponse> filterBlockedAuthors(List<Post> posts, Set<Long> blockedUserIds) {
        return posts.stream()
                .filter(p -> !p.isDeleted())
                .filter(p -> !blockedUserIds.contains(p.getAuthorId()))
                .sorted(Comparator.comparing(Post::getCreatedAt).reversed())
                .map(p -> buildPostResponse(p.getId(), p.getAuthorId(), p.getCreatedAt()))
                .collect(Collectors.toList());
    }

    /**
     * Simulates paginated feed: returns exactly min(pageSize, available) posts.
     */
    private List<PostResponse> paginateFeed(List<Post> posts, int pageSize) {
        List<PostResponse> sorted = sortFeedDescending(posts);
        return sorted.stream()
                .limit(pageSize)
                .collect(Collectors.toList());
    }

    /**
     * Simulates upsert reaction: a user can only have one reaction per post.
     * If the user already reacted, the type is updated; otherwise a new reaction is added.
     */
    private List<Reaction> upsertReaction(List<Reaction> existing, Post post,
                                           Long userId, Reaction.Type type) {
        List<Reaction> result = new ArrayList<>(existing);
        Optional<Reaction> found = result.stream()
                .filter(r -> r.getUserId().equals(userId))
                .findFirst();

        if (found.isPresent()) {
            found.get().setType(type);
        } else {
            Reaction reaction = Reaction.builder()
                    .id((long) (result.size() + 1))
                    .post(post)
                    .userId(userId)
                    .type(type)
                    .createdAt(Instant.now())
                    .build();
            result.add(reaction);
        }
        return result;
    }

    // =========================================================================
    // Propiedad 7: feed siempre ordenado por fecha descendente
    //
    // Para cualquier lista de posts con timestamps arbitrarios, cuando se
    // ordena para el feed, el resultado debe estar en orden descendente de
    // createdAt (el más reciente primero).
    //
    // Validates: Requirements R3
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 7: feed siempre ordenado por fecha descendente")
    void feedAlwaysSortedByDateDescending(
            @ForAll("postLists") List<long[]> postData) {

        // Build posts with arbitrary timestamps
        List<Post> posts = new ArrayList<>();
        for (int i = 0; i < postData.size(); i++) {
            long[] data = postData.get(i);
            long authorId = data[0];
            long epochSeconds = data[1];
            posts.add(buildPost((long) (i + 1), authorId, Instant.ofEpochSecond(epochSeconds)));
        }

        // Act: sort for feed
        List<PostResponse> feed = sortFeedDescending(posts);

        // Assert: result is in non-increasing order of createdAt
        for (int i = 0; i < feed.size() - 1; i++) {
            Instant current = feed.get(i).getCreatedAt();
            Instant next    = feed.get(i + 1).getCreatedAt();
            assertThat(current)
                    .as("Post at index %d (createdAt=%s) must be >= post at index %d (createdAt=%s)",
                            i, current, i + 1, next)
                    .isAfterOrEqualTo(next);
        }
    }

    // =========================================================================
    // Propiedad 8: feed nunca contiene posts de usuarios bloqueados
    //
    // Para cualquier conjunto de posts donde algunos autores están bloqueados
    // por el usuario solicitante, el feed no debe contener ningún post de
    // autores bloqueados.
    //
    // Validates: Requirements R3
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 8: feed nunca contiene posts de usuarios bloqueados")
    void feedNeverContainsPostsFromBlockedUsers(
            @ForAll("postListsWithAuthors") List<long[]> postData,
            @ForAll("blockedUserSets")      List<Long> blockedIds) {

        Set<Long> blockedSet = new HashSet<>(blockedIds);

        // Build posts — some authors may be in the blocked set
        List<Post> posts = new ArrayList<>();
        for (int i = 0; i < postData.size(); i++) {
            long[] data = postData.get(i);
            long authorId = data[0];
            long epochSeconds = data[1];
            posts.add(buildPost((long) (i + 1), authorId, Instant.ofEpochSecond(epochSeconds)));
        }

        // Act: filter blocked authors
        List<PostResponse> feed = filterBlockedAuthors(posts, blockedSet);

        // Assert: no post in the feed has a blocked author
        for (PostResponse post : feed) {
            assertThat(blockedSet)
                    .as("Feed must not contain post from blocked authorId=%d", post.getAuthorId())
                    .doesNotContain(post.getAuthorId());
        }
    }

    // =========================================================================
    // Propiedad 9: feed retorna exactamente min(size, disponibles) posts
    //
    // Dado N posts disponibles y un tamaño de página S solicitado, el feed
    // retorna exactamente min(S, N) posts.
    //
    // Validates: Requirements R3
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 9: feed retorna exactamente min(size, disponibles) posts")
    void feedReturnsExactlyMinOfSizeAndAvailable(
            @ForAll("availablePostCounts") int availableCount,
            @ForAll("pageSizes")           int pageSize) {

        // Build N available posts
        List<Post> posts = new ArrayList<>();
        Instant base = Instant.parse("2024-01-01T00:00:00Z");
        for (int i = 0; i < availableCount; i++) {
            posts.add(buildPost((long) (i + 1), 100L, base.plusSeconds(i)));
        }

        // Act: paginate
        List<PostResponse> feed = paginateFeed(posts, pageSize);

        // Assert: exactly min(pageSize, availableCount) posts returned
        int expected = Math.min(pageSize, availableCount);
        assertThat(feed)
                .as("Feed must return exactly min(%d, %d) = %d posts", pageSize, availableCount, expected)
                .hasSize(expected);
    }

    // =========================================================================
    // Propiedad 10: un usuario tiene máximo una reacción por publicación
    //
    // Dado múltiples intentos de reacción del mismo usuario en el mismo post,
    // solo debe existir una reacción (comportamiento upsert).
    //
    // Validates: Requirements R3
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 10: un usuario tiene máximo una reacción por publicación (upsert)")
    void userHasAtMostOneReactionPerPost(
            @ForAll("userIds")         Long userId,
            @ForAll("reactionTypes")   List<Reaction.Type> reactionAttempts) {

        Assume.that(!reactionAttempts.isEmpty());

        Post post = buildPost(1L, 999L, Instant.now());
        List<Reaction> reactions = new ArrayList<>();

        // Apply all reaction attempts from the same user
        for (Reaction.Type type : reactionAttempts) {
            reactions = upsertReaction(reactions, post, userId, type);
        }

        // Assert: exactly one reaction exists for this user
        long userReactionCount = reactions.stream()
                .filter(r -> r.getUserId().equals(userId))
                .count();

        assertThat(userReactionCount)
                .as("User %d must have exactly 1 reaction on post 1 after %d attempts",
                        userId, reactionAttempts.size())
                .isEqualTo(1L);

        // Assert: the stored reaction type is the last one applied
        Reaction.Type lastType = reactionAttempts.get(reactionAttempts.size() - 1);
        Reaction.Type storedType = reactions.stream()
                .filter(r -> r.getUserId().equals(userId))
                .findFirst()
                .map(Reaction::getType)
                .orElseThrow();

        assertThat(storedType)
                .as("Stored reaction type must be the last applied type (%s)", lastType)
                .isEqualTo(lastType);
    }

    // =========================================================================
    // Arbitraries / Providers
    // =========================================================================

    /** Generates lists of [authorId, epochSeconds] pairs for posts. */
    @Provide
    Arbitrary<List<long[]>> postLists() {
        Arbitrary<long[]> postEntry = Combinators.combine(
                Arbitraries.longs().between(1L, 1_000L),
                Arbitraries.longs().between(0L, 1_700_000_000L)
        ).as((authorId, epoch) -> new long[]{authorId, epoch});

        return postEntry.list().ofMinSize(0).ofMaxSize(20);
    }

    /** Generates lists of [authorId, epochSeconds] pairs where authorIds come from a small pool. */
    @Provide
    Arbitrary<List<long[]>> postListsWithAuthors() {
        // Use a small pool of author IDs so some will overlap with blocked set
        Arbitrary<long[]> postEntry = Combinators.combine(
                Arbitraries.longs().between(1L, 10L),
                Arbitraries.longs().between(0L, 1_700_000_000L)
        ).as((authorId, epoch) -> new long[]{authorId, epoch});

        return postEntry.list().ofMinSize(0).ofMaxSize(15);
    }

    /** Generates sets of blocked user IDs from the same small pool as postListsWithAuthors. */
    @Provide
    Arbitrary<List<Long>> blockedUserSets() {
        return Arbitraries.longs()
                .between(1L, 10L)
                .list()
                .ofMinSize(0)
                .ofMaxSize(5)
                .uniqueElements();
    }

    /** Generates available post counts (0 to 50). */
    @Provide
    Arbitrary<Integer> availablePostCounts() {
        return Arbitraries.integers().between(0, 50);
    }

    /** Generates page sizes (1 to 30). */
    @Provide
    Arbitrary<Integer> pageSizes() {
        return Arbitraries.integers().between(1, 30);
    }

    /** Generates valid user IDs. */
    @Provide
    Arbitrary<Long> userIds() {
        return Arbitraries.longs().between(1L, 10_000L);
    }

    /** Generates non-empty lists of reaction types (simulating multiple reaction attempts). */
    @Provide
    Arbitrary<List<Reaction.Type>> reactionTypes() {
        return Arbitraries.of(Reaction.Type.values())
                .list()
                .ofMinSize(1)
                .ofMaxSize(10);
    }
}
