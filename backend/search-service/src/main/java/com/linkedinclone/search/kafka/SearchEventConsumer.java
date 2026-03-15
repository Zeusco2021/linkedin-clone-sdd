package com.linkedinclone.search.kafka;

import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.search.service.IndexService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Consumes Kafka events and keeps OpenSearch indices up to date in real time.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SearchEventConsumer {

    private final IndexService indexService;

    /** user.profile.updated → update users_index */
    @KafkaListener(topics = KafkaTopics.USER_PROFILE_UPDATED, groupId = "search-service")
    public void onUserProfileUpdated(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        Map<String, Object> p = record.value();
        String id = String.valueOf(p.get("userId"));
        Map<String, Object> doc = new HashMap<>();
        putIfPresent(doc, "fullName", p.get("fullName"));
        putIfPresent(doc, "headline", p.get("headline"));
        putIfPresent(doc, "skills",   p.get("skills"));
        putIfPresent(doc, "location", p.get("location"));
        doc.put("id", id);
        indexService.updateDocument(IndexService.USERS_INDEX, id, doc);
        log.info("Updated users_index for userId={}", id);
        ack.acknowledge();
    }

    /** post.created → index in posts_index */
    @KafkaListener(topics = KafkaTopics.POST_CREATED, groupId = "search-service")
    public void onPostCreated(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        Map<String, Object> p = record.value();
        String id = String.valueOf(p.get("postId"));
        Map<String, Object> doc = new HashMap<>();
        doc.put("id", id);
        putIfPresent(doc, "content",    p.get("content"));
        putIfPresent(doc, "authorName", p.get("authorName"));
        putIfPresent(doc, "createdAt",  p.get("createdAt"));
        indexService.indexDocument(IndexService.POSTS_INDEX, id, doc);
        log.info("Indexed post id={} in posts_index", id);
        ack.acknowledge();
    }

    /** job.created → index in jobs_index */
    @KafkaListener(topics = KafkaTopics.JOB_CREATED, groupId = "search-service")
    public void onJobCreated(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        Map<String, Object> p = record.value();
        String id = String.valueOf(p.get("jobId"));
        Map<String, Object> doc = new HashMap<>();
        doc.put("id", id);
        putIfPresent(doc, "title",          p.get("title"));
        putIfPresent(doc, "description",    p.get("description"));
        putIfPresent(doc, "location",       p.get("location"));
        putIfPresent(doc, "companyName",    p.get("companyName"));
        putIfPresent(doc, "skills",         p.get("skills"));
        putIfPresent(doc, "remote",         p.get("remote"));
        putIfPresent(doc, "employmentType", p.get("employmentType"));
        indexService.indexDocument(IndexService.JOBS_INDEX, id, doc);
        log.info("Indexed job id={} in jobs_index", id);
        ack.acknowledge();
    }

    /** company.updated → update companies_index */
    @KafkaListener(topics = KafkaTopics.COMPANY_UPDATED, groupId = "search-service")
    public void onCompanyUpdated(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        Map<String, Object> p = record.value();
        String id = String.valueOf(p.get("companyId"));
        Map<String, Object> doc = new HashMap<>();
        doc.put("id", id);
        putIfPresent(doc, "name",     p.get("name"));
        putIfPresent(doc, "industry", p.get("industry"));
        putIfPresent(doc, "location", p.get("location"));
        putIfPresent(doc, "size",     p.get("size"));
        indexService.updateDocument(IndexService.COMPANIES_INDEX, id, doc);
        log.info("Updated companies_index for companyId={}", id);
        ack.acknowledge();
    }

    private void putIfPresent(Map<String, Object> doc, String key, Object value) {
        if (value != null) {
            doc.put(key, value);
        }
    }
}
