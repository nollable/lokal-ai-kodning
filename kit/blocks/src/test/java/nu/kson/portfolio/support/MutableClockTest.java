package nu.kson.portfolio.support;

import nu.kson.portfolio.application.homelab.port.out.SourceUnavailableException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class MutableClockTest {

    private static final Instant START = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void instantReturnsTheStartInstant() {
        // TODO(loop): new MutableClock(START).instant() is START
    }

    @Test
    void advanceMovesTheInstantForward() {
        // TODO(loop): advance(Duration.ofSeconds(30)) gives START.plusSeconds(30)
    }

    @Test
    void setReplacesTheInstant() {
        // TODO(loop): set(Instant.parse("2027-05-05T12:00:00Z")) gives that instant
    }

    @Test
    void sourceUnavailableExceptionKeepsMessageAndCause() {
        // TODO(loop): new SourceUnavailableException("down", cause) has getMessage() "down" and getCause() cause
    }
}
