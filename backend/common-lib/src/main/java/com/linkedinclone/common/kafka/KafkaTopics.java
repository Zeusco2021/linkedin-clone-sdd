package com.linkedinclone.common.kafka;

/**
 * Centralized constants for all Kafka topics used across microservices.
 */
public final class KafkaTopics {

    private KafkaTopics() {}

    // Auth / User events
    public static final String USER_REGISTERED          = "user.registered";
    public static final String USER_PROFILE_UPDATED     = "user.profile.updated";
    public static final String USER_ACCOUNT_DELETED     = "user.account.deleted";
    public static final String USER_CONNECTION_REQUESTED = "user.connection.requested";
    public static final String USER_CONNECTION_ACCEPTED  = "user.connection.accepted";
    public static final String USER_CONNECTION_REMOVED   = "user.connection.removed";

    // Post / Feed events
    public static final String POST_CREATED             = "post.created";
    public static final String POST_UPDATED             = "post.updated";
    public static final String POST_DELETED             = "post.deleted";
    public static final String POST_REACTION_ADDED      = "post.reaction.added";
    public static final String POST_COMMENT_ADDED       = "post.comment.added";

    // Messaging events
    public static final String MESSAGE_SENT             = "message.sent";

    // Job events
    public static final String JOB_CREATED              = "job.created";
    public static final String JOB_APPLICATION_SUBMITTED = "job.application.submitted";

    // Company events
    public static final String COMPANY_CREATED          = "company.created";
    public static final String COMPANY_UPDATED          = "company.updated";

    // Media events
    public static final String MEDIA_UPLOADED           = "media.uploaded";
    public static final String MEDIA_MALWARE_DETECTED   = "media.malware.detected";

    // Notification events
    public static final String NOTIFICATION_CREATED     = "notification.created";

    // DLQ suffix
    public static final String DLQ_SUFFIX               = ".DLQ";

    public static String dlq(String topic) {
        return topic + DLQ_SUFFIX;
    }
}
