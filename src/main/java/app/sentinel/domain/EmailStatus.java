package app.sentinel.domain;

public enum EmailStatus {
    RECEIVED,
    NORMALIZED,
    QUEUED,
    CLASSIFYING,
    CLASSIFIED,
    REVIEW_REQUIRED,
    RETRY_PENDING,
    FAILED,
    RECLASSIFYING
}
