package com.linkedinclone.search.service;

import com.linkedinclone.search.dto.SearchResponse;
import com.linkedinclone.search.dto.SearchResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.action.search.SearchRequest;
import org.opensearch.action.search.SearchResponse.Clusters;
import org.opensearch.client.RequestOptions;
import org.opensearch.client.RestHighLevelClient;
import org.opensearch.index.query.BoolQueryBuilder;
import org.opensearch.index.query.QueryBuilders;
import org.opensearch.search.SearchHit;
import org.opensearch.search.builder.SearchSourceBuilder;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchService {

    private final RestHighLevelClient client;

    // ── Generic multi-index search ────────────────────────────────────────────

    @Cacheable(value = "search", key = "#type + ':' + #query + ':' + #page + ':' + #size")
    public SearchResponse search(String query, String type, int page, int size) {
        String[] indices = resolveIndices(type);
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                .should(QueryBuilders.multiMatchQuery(query,
                        "fullName", "headline", "title", "description",
                        "content", "name", "authorName"));
        return executeSearch(indices, boolQuery, page, size);
    }

    // ── Filtered searches ─────────────────────────────────────────────────────

    @Cacheable(value = "search", key = "'users:' + #skills + ':' + #location + ':' + #page + ':' + #size")
    public SearchResponse searchUsers(String skills, String location, int page, int size) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();
        if (skills != null && !skills.isBlank()) {
            boolQuery.filter(QueryBuilders.termQuery("skills", skills));
        }
        if (location != null && !location.isBlank()) {
            boolQuery.filter(QueryBuilders.matchQuery("location", location));
        }
        if (!boolQuery.hasClauses()) {
            boolQuery.must(QueryBuilders.matchAllQuery());
        }
        return executeSearch(new String[]{IndexService.USERS_INDEX}, boolQuery, page, size);
    }

    @Cacheable(value = "search", key = "'jobs:' + #title + ':' + #location + ':' + #remote + ':' + #page + ':' + #size")
    public SearchResponse searchJobs(String title, String location, Boolean remote, int page, int size) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();
        if (title != null && !title.isBlank()) {
            boolQuery.must(QueryBuilders.matchQuery("title", title));
        }
        if (location != null && !location.isBlank()) {
            boolQuery.filter(QueryBuilders.matchQuery("location", location));
        }
        if (remote != null) {
            boolQuery.filter(QueryBuilders.termQuery("remote", remote));
        }
        if (!boolQuery.hasClauses()) {
            boolQuery.must(QueryBuilders.matchAllQuery());
        }
        return executeSearch(new String[]{IndexService.JOBS_INDEX}, boolQuery, page, size);
    }

    @Cacheable(value = "search", key = "'companies:' + #industry + ':' + #page + ':' + #size")
    public SearchResponse searchCompanies(String industry, int page, int size) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();
        if (industry != null && !industry.isBlank()) {
            boolQuery.filter(QueryBuilders.termQuery("industry", industry));
        } else {
            boolQuery.must(QueryBuilders.matchAllQuery());
        }
        return executeSearch(new String[]{IndexService.COMPANIES_INDEX}, boolQuery, page, size);
    }

    // ── Internal helper ───────────────────────────────────────────────────────

    private SearchResponse executeSearch(String[] indices, BoolQueryBuilder query, int page, int size) {
        SearchSourceBuilder source = new SearchSourceBuilder()
                .query(query)
                .from(page * size)
                .size(size);

        SearchRequest request = new SearchRequest(indices).source(source);
        try {
            org.opensearch.action.search.SearchResponse response =
                    client.search(request, RequestOptions.DEFAULT);

            List<SearchResult> hits = Arrays.stream(response.getHits().getHits())
                    .map(this::toResult)
                    .toList();

            long total = response.getHits().getTotalHits().value;
            int totalPages = (int) Math.ceil((double) total / size);

            return SearchResponse.builder()
                    .hits(hits)
                    .total(total)
                    .page(page)
                    .size(size)
                    .totalPages(totalPages)
                    .build();
        } catch (IOException e) {
            log.error("OpenSearch query failed: {}", e.getMessage());
            return SearchResponse.builder().hits(List.of()).total(0).page(page).size(size).totalPages(0).build();
        }
    }

    private SearchResult toResult(SearchHit hit) {
        return SearchResult.builder()
                .id(hit.getId())
                .index(hit.getIndex())
                .score(hit.getScore())
                .source(hit.getSourceAsMap())
                .build();
    }

    private String[] resolveIndices(String type) {
        if (type == null) {
            return new String[]{
                IndexService.USERS_INDEX, IndexService.JOBS_INDEX,
                IndexService.COMPANIES_INDEX, IndexService.POSTS_INDEX
            };
        }
        return switch (type.toLowerCase()) {
            case "users"     -> new String[]{IndexService.USERS_INDEX};
            case "jobs"      -> new String[]{IndexService.JOBS_INDEX};
            case "companies" -> new String[]{IndexService.COMPANIES_INDEX};
            case "posts"     -> new String[]{IndexService.POSTS_INDEX};
            default          -> new String[]{
                IndexService.USERS_INDEX, IndexService.JOBS_INDEX,
                IndexService.COMPANIES_INDEX, IndexService.POSTS_INDEX
            };
        };
    }
}
