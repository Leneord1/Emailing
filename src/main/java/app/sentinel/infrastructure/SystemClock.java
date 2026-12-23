package app.sentinel.infrastructure;

import app.sentinel.application.port.ClockPort;

import java.time.Instant;

public final class SystemClock implements ClockPort {
    @Override
    public Instant now() {
        return Instant.now();
    }
}
