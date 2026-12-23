package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.FeedbackRepository;
import app.sentinel.domain.Feedback;

public final class JdbcFeedbackRepository implements FeedbackRepository {
    private final Database database;

    public JdbcFeedbackRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Feedback feedback) {
        JdbcSupport.execute(database, """
                INSERT INTO feedback(id, classification_id, action, correction, create_rule, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, ps -> {
            ps.setString(1, feedback.id());
            ps.setString(2, feedback.classificationId());
            ps.setString(3, feedback.action().name());
            ps.setString(4, feedback.correction());
            ps.setInt(5, feedback.createRule() ? 1 : 0);
            ps.setString(6, JdbcSupport.text(feedback.createdAt()));
        });
    }
}
