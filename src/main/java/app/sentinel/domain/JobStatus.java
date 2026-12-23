package app.sentinel.domain;

public enum JobStatus {
    QUEUED,
    CLASSIFYING,
    COMPLETED,
    RETRY_PENDING,
    FAILED
}
