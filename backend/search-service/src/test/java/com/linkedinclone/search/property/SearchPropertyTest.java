package com.linkedinclone.search.property;

import com.linkedinclone.search.dto.SearchResult;
import net.jqwik.api.*;
import net.jqwik.api.constraints.NotBlank;

import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based tests for Search Service using jqwik.
 *
 * Validates: Requirements R7 — search filters are inclusive and correct.
 *
 * Property 14: filtros de búsqueda son inclusivos y correctos.
 *
 * These tests exercise the in-memory filter logic that mirrors what the
 * SearchService builds as OpenSearch BoolQuery filters, without requiring
 * a live OpenSearch instance.
 */
class SearchPropertyTest {

    // -------------------------------------------------------------------------
    // In-memory filter helpers (mirror SearchService BoolQuery logic)
    // -------------------------------------------------------------------------

    /** Simulates searchUsers: filter by skills (exact term) and/or location (contains). */
    private List<SearchResult> filterUsers(List<SearchResult> candidates,
                                           String skills, String location) {
        return candidates.stream()
                .filter(r -> {
                    if (skills != null && !skills.isBlank()) {
                        Object rawSkills = r.getSource().get("skills");
                        if (rawSkills == null) return false;
                        // skills is stored as a list of keywords
                        List<?> skillList = rawSkills instanceof List<?>
                                ? (List<?>) rawSkills
                                : List.of(rawSkills.toString());
                        if (skillList.stream().noneMatch(s -> s.toString().equalsIgnoreCase(skills))) {
                            return false;
                        }
                    }
                    if (location != null && !location.isBlank()) {
                        Object loc = r.getSource().get("location");
                        if (loc == null) return false;
                        if (!loc.toString().toLowerCase().contains(location.toLowerCase())) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    /** Simulates searchJobs: filter by title (match), location (contains), remote (exact). */
    private List<SearchResult> filterJobs(List<SearchResult> candidates,
                                          String title, String location, Boolean remote) {
        return candidates.stream()
                .filter(r -> {
                    if (title != null && !title.isBlank()) {
                        Object t = r.getSource().get("title");
                        if (t == null) return false;
                        if (!t.toString().toLowerCase().contains(title.toLowerCase())) return false;
                    }
                    if (location != null && !location.isBlank()) {
                        Object loc = r.getSource().get("location");
                        if (loc == null) return false;
                        if (!loc.toString().toLowerCase().contains(location.toLowerCase())) return false;
                    }
                    if (remote != null) {
                        Object rem = r.getSource().get("remote");
                        if (rem == null) return false;
                        if (!Boolean.valueOf(rem.toString()).equals(remote)) return false;
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    /** Simulates searchCompanies: filter by industry (exact term). */
    private List<SearchResult> filterCompanies(List<SearchResult> candidates, String industry) {
        return candidates.stream()
                .filter(r -> {
                    if (industry != null && !industry.isBlank()) {
                        Object ind = r.getSource().get("industry");
                        if (ind == null) return false;
                        return ind.toString().equalsIgnoreCase(industry);
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    // =========================================================================
    // Propiedad 14a: filtro de skills en usuarios es inclusivo y correcto
    //
    // Para cualquier conjunto de candidatos de usuario, si se filtra por una
    // skill específica, todos los resultados deben contener esa skill y ningún
    // resultado debe carecer de ella.
    //
    // Validates: Requirements R7
    // =========================================================================

    @Property(tries = 200)
    @Label("Propiedad 14a: filtro de skills en usuarios es inclusivo y correcto")
    void userSkillFilterIsInclusiveAndCorrect(
            @ForAll("userCandidates") List<SearchResult> candidates,
            @ForAll("skillValues")    String skillFilter) {

        List<SearchResult> results = filterUsers(candidates, skillFilter, null);

        // All returned results must contain the skill
        for (SearchResult r : results) {
            Object rawSkills = r.getSource().get("skills");
            assertThat(rawSkills)
                    .as("Result id=%s must have a 'skills' field", r.getId())
                    .isNotNull();

            List<?> skillList = rawSkills instanceof List<?>
                    ? (List<?>) rawSkills
                    : List.of(rawSkills.toString());

            boolean hasSkill = skillList.stream()
                    .anyMatch(s -> s.toString().equalsIgnoreCase(skillFilter));
            assertThat(hasSkill)
                    .as("Result id=%s must contain skill '%s', but skills=%s",
                            r.getId(), skillFilter, skillList)
                    .isTrue();
        }

        // No candidate with the skill should be excluded
        long expectedCount = candidates.stream()
                .filter(r -> {
                    Object rawSkills = r.getSource().get("skills");
                    if (rawSkills == null) return false;
                    List<?> skillList = rawSkills instanceof List<?>
                            ? (List<?>) rawSkills
                            : List.of(rawSkills.toString());
                    return skillList.stream().anyMatch(s -> s.toString().equalsIgnoreCase(skillFilter));
                })
                .count();

        assertThat(results)
                .as("Filter must include all %d candidates with skill '%s'", expectedCount, skillFilter)
                .hasSize((int) expectedCount);
    }

    // =========================================================================
    // Propiedad 14b: filtro de remote en empleos es exacto
    //
    // Para cualquier conjunto de candidatos de empleo, si se filtra por
    // remote=true, todos los resultados deben tener remote=true y ninguno
    // remote=false, y viceversa.
    //
    // Validates: Requirements R7
    // =========================================================================

    @Property(tries = 200)
    @Label("Propiedad 14b: filtro de remote en empleos es exacto")
    void jobRemoteFilterIsExact(
            @ForAll("jobCandidates") List<SearchResult> candidates,
            @ForAll                  boolean remoteFilter) {

        List<SearchResult> results = filterJobs(candidates, null, null, remoteFilter);

        // All returned results must match the remote flag
        for (SearchResult r : results) {
            Object rem = r.getSource().get("remote");
            assertThat(rem)
                    .as("Result id=%s must have a 'remote' field", r.getId())
                    .isNotNull();
            assertThat(Boolean.valueOf(rem.toString()))
                    .as("Result id=%s must have remote=%b", r.getId(), remoteFilter)
                    .isEqualTo(remoteFilter);
        }

        // No candidate with matching remote flag should be excluded
        long expectedCount = candidates.stream()
                .filter(r -> {
                    Object rem = r.getSource().get("remote");
                    return rem != null && Boolean.valueOf(rem.toString()).equals(remoteFilter);
                })
                .count();

        assertThat(results)
                .as("Filter must include all %d candidates with remote=%b", expectedCount, remoteFilter)
                .hasSize((int) expectedCount);
    }

    // =========================================================================
    // Propiedad 14c: filtro de industry en empresas es exacto
    //
    // Para cualquier conjunto de candidatos de empresa, si se filtra por una
    // industria específica, todos los resultados deben pertenecer a esa
    // industria y ningún resultado de otra industria debe aparecer.
    //
    // Validates: Requirements R7
    // =========================================================================

    @Property(tries = 200)
    @Label("Propiedad 14c: filtro de industry en empresas es exacto")
    void companyIndustryFilterIsExact(
            @ForAll("companyCandidates") List<SearchResult> candidates,
            @ForAll("industryValues")    String industryFilter) {

        List<SearchResult> results = filterCompanies(candidates, industryFilter);

        // All returned results must match the industry
        for (SearchResult r : results) {
            Object ind = r.getSource().get("industry");
            assertThat(ind)
                    .as("Result id=%s must have an 'industry' field", r.getId())
                    .isNotNull();
            assertThat(ind.toString())
                    .as("Result id=%s must have industry='%s'", r.getId(), industryFilter)
                    .isEqualToIgnoringCase(industryFilter);
        }

        // No candidate with matching industry should be excluded
        long expectedCount = candidates.stream()
                .filter(r -> {
                    Object ind = r.getSource().get("industry");
                    return ind != null && ind.toString().equalsIgnoreCase(industryFilter);
                })
                .count();

        assertThat(results)
                .as("Filter must include all %d candidates with industry='%s'", expectedCount, industryFilter)
                .hasSize((int) expectedCount);
    }

    // =========================================================================
    // Propiedad 14d: filtros combinados son más restrictivos que filtros individuales
    //
    // Aplicar dos filtros simultáneamente (skills + location) debe producir un
    // subconjunto de los resultados de cada filtro individual.
    //
    // Validates: Requirements R7
    // =========================================================================

    @Property(tries = 200)
    @Label("Propiedad 14d: filtros combinados son más restrictivos que filtros individuales")
    void combinedFiltersAreMoreRestrictiveThanIndividual(
            @ForAll("userCandidates") List<SearchResult> candidates,
            @ForAll("skillValues")    String skillFilter,
            @ForAll("locationValues") String locationFilter) {

        List<SearchResult> bySkillOnly     = filterUsers(candidates, skillFilter, null);
        List<SearchResult> byLocationOnly  = filterUsers(candidates, null, locationFilter);
        List<SearchResult> byCombined      = filterUsers(candidates, skillFilter, locationFilter);

        Set<String> skillIds    = bySkillOnly.stream().map(SearchResult::getId).collect(Collectors.toSet());
        Set<String> locationIds = byLocationOnly.stream().map(SearchResult::getId).collect(Collectors.toSet());
        Set<String> combinedIds = byCombined.stream().map(SearchResult::getId).collect(Collectors.toSet());

        // Combined results must be a subset of each individual filter
        assertThat(skillIds)
                .as("Combined results must be a subset of skill-only results")
                .containsAll(combinedIds);

        assertThat(locationIds)
                .as("Combined results must be a subset of location-only results")
                .containsAll(combinedIds);
    }

    // =========================================================================
    // Propiedad 14e: sin filtros activos, todos los candidatos son retornados
    //
    // Cuando no se especifica ningún filtro (null/blank), el resultado debe
    // incluir todos los candidatos disponibles.
    //
    // Validates: Requirements R7
    // =========================================================================

    @Property(tries = 100)
    @Label("Propiedad 14e: sin filtros activos, todos los candidatos son retornados")
    void noFiltersReturnsAllCandidates(
            @ForAll("userCandidates") List<SearchResult> candidates) {

        List<SearchResult> results = filterUsers(candidates, null, null);

        assertThat(results)
                .as("With no filters, all %d candidates must be returned", candidates.size())
                .hasSize(candidates.size());
    }

    // =========================================================================
    // Arbitraries / Providers
    // =========================================================================

    private static final List<String> SKILL_POOL     = List.of("Java", "Python", "React", "Kubernetes", "SQL");
    private static final List<String> LOCATION_POOL  = List.of("Madrid", "Barcelona", "Remote", "London", "Berlin");
    private static final List<String> INDUSTRY_POOL  = List.of("Technology", "Finance", "Healthcare", "Education", "Retail");

    @Provide
    Arbitrary<String> skillValues() {
        return Arbitraries.of(SKILL_POOL);
    }

    @Provide
    Arbitrary<String> locationValues() {
        return Arbitraries.of(LOCATION_POOL);
    }

    @Provide
    Arbitrary<String> industryValues() {
        return Arbitraries.of(INDUSTRY_POOL);
    }

    /** Generates user search result candidates with skills and location fields. */
    @Provide
    Arbitrary<List<SearchResult>> userCandidates() {
        Arbitrary<SearchResult> candidate = Combinators.combine(
                Arbitraries.integers().between(1, 1000).map(Object::toString),
                Arbitraries.of(SKILL_POOL).list().ofMinSize(0).ofMaxSize(3).uniqueElements(),
                Arbitraries.of(LOCATION_POOL)
        ).as((id, skills, location) -> SearchResult.builder()
                .id(id)
                .index("users_index")
                .score(1.0f)
                .source(Map.of("skills", skills, "location", location))
                .build());

        return candidate.list().ofMinSize(0).ofMaxSize(20).uniqueElements(SearchResult::getId);
    }

    /** Generates job search result candidates with title, location, and remote fields. */
    @Provide
    Arbitrary<List<SearchResult>> jobCandidates() {
        Arbitrary<SearchResult> candidate = Combinators.combine(
                Arbitraries.integers().between(1, 1000).map(Object::toString),
                Arbitraries.of("Software Engineer", "Data Scientist", "Product Manager",
                               "DevOps Engineer", "UX Designer"),
                Arbitraries.of(LOCATION_POOL),
                Arbitraries.of(true, false)
        ).as((id, title, location, remote) -> SearchResult.builder()
                .id(id)
                .index("jobs_index")
                .score(1.0f)
                .source(Map.of("title", title, "location", location, "remote", remote))
                .build());

        return candidate.list().ofMinSize(0).ofMaxSize(20).uniqueElements(SearchResult::getId);
    }

    /** Generates company search result candidates with industry field. */
    @Provide
    Arbitrary<List<SearchResult>> companyCandidates() {
        Arbitrary<SearchResult> candidate = Combinators.combine(
                Arbitraries.integers().between(1, 1000).map(Object::toString),
                Arbitraries.of(INDUSTRY_POOL)
        ).as((id, industry) -> SearchResult.builder()
                .id(id)
                .index("companies_index")
                .score(1.0f)
                .source(Map.of("industry", industry))
                .build());

        return candidate.list().ofMinSize(0).ofMaxSize(20).uniqueElements(SearchResult::getId);
    }
}
