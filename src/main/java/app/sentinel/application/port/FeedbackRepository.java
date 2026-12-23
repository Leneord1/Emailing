package app.sentinel.application.port;

import app.sentinel.domain.Feedback;

public interface FeedbackRepository {
    void save(Feedback feedback);
}
