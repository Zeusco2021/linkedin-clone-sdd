package com.linkedinclone.search.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.action.delete.DeleteRequest;
import org.opensearch.action.index.IndexRequest;
import org.opensearch.action.update.UpdateRequest;
import org.opensearch.client.RequestOptions;
import org.opensearch.client.RestHighLevelClient;
import org.opensearch.client.indices.CreateIndexRequest;
import org.opensearch.client.indices.GetIndexRequest;
import org.opensearch.common.xcontent.XContentType;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class IndexService {

    public static final String USERS_INDEX     = "users_index";
    public static final String JOBS_INDEX      = "jobs_index";
    public static final String COMPANIES_INDEX = "companies_index";
    public static final String POSTS_INDEX     = "posts_index";

    private final RestHighLevelClient client;

    @EventListener(ApplicationReadyEvent.class)
    public void initIndices() {
        createIndexIfAbsent(USERS_INDEX,     usersMapping());
        createIndexIfAbsent(JOBS_INDEX,      jobsMapping());
        createIndexIfAbsent(COMPANIES_INDEX, companiesMapping());
        createIndexIfAbsent(POSTS_INDEX,     postsMapping());
    }

    private void createIndexIfAbsent(String index, String mapping) {
        try {
            boolean exists = client.indices()
                    .exists(new GetIndexRequest(index), RequestOptions.DEFAULT);
            if (!exists) {
                CreateIndexRequest req = new CreateIndexRequest(index);
                req.mapping(mapping, XContentType.JSON);
                client.indices().create(req, RequestOptions.DEFAULT);
                log.info("Created OpenSearch index: {}", index);
            }
        } catch (IOException e) {
            log.warn("Could not create index {}: {}", index, e.getMessage());
        }
    }

    public void indexDocument(String index, String id, Map<String, Object> document) {
        try {
            IndexRequest req = new IndexRequest(index).id(id).source(document);
            client.index(req, RequestOptions.DEFAULT);
        } catch (IOException e) {
            log.error("Failed to index document id={} in {}: {}", id, index, e.getMessage());
        }
    }

    public void updateDocument(String index, String id, Map<String, Object> document) {
        try {
            UpdateRequest req = new UpdateRequest(index, id).doc(document).docAsUpsert(true);
            client.update(req, RequestOptions.DEFAULT);
        } catch (IOException e) {
            log.error("Failed to update document id={} in {}: {}", id, index, e.getMessage());
        }
    }

    public void deleteDocument(String index, String id) {
        try {
            client.delete(new DeleteRequest(index, id), RequestOptions.DEFAULT);
        } catch (IOException e) {
            log.error("Failed to delete document id={} in {}: {}", id, index, e.getMessage());
        }
    }

    // ── Mappings ──────────────────────────────────────────────────────────────

    private String usersMapping() {
        return """
            {
              "properties": {
                "id":       { "type": "keyword" },
                "fullName": { "type": "text", "analyzer": "standard" },
                "headline": { "type": "text" },
                "skills":   { "type": "keyword" },
                "location": { "type": "text" }
              }
            }
            """;
    }

    private String jobsMapping() {
        return """
            {
              "properties": {
                "id":             { "type": "keyword" },
                "title":          { "type": "text", "analyzer": "standard" },
                "description":    { "type": "text" },
                "location":       { "type": "text" },
                "companyName":    { "type": "text" },
                "skills":         { "type": "keyword" },
                "remote":         { "type": "boolean" },
                "employmentType": { "type": "keyword" }
              }
            }
            """;
    }

    private String companiesMapping() {
        return """
            {
              "properties": {
                "id":       { "type": "keyword" },
                "name":     { "type": "text", "analyzer": "standard" },
                "industry": { "type": "keyword" },
                "location": { "type": "text" },
                "size":     { "type": "keyword" }
              }
            }
            """;
    }

    private String postsMapping() {
        return """
            {
              "properties": {
                "id":         { "type": "keyword" },
                "content":    { "type": "text", "analyzer": "standard" },
                "authorName": { "type": "text" },
                "createdAt":  { "type": "date" }
              }
            }
            """;
    }
}
