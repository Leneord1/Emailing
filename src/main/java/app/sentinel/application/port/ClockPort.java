package app.sentinel.application.port;

import java.time.Instant;

public interface ClockPort {
    Instant now();
}
