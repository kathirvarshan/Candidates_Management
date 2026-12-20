package com.candidates.common.id;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Component;

/**
 * Generates version 7 UUIDs: a 48-bit millisecond timestamp followed by random bits.
 * They are unguessable like random UUIDs but roughly ordered by creation time,
 * which keeps the unique index on the uuid column compact.
 */
@Component
public class UuidV7Generator {

    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public UuidV7Generator(Clock clock) {
        this.clock = clock;
    }

    public String next() {
        long timestamp = clock.millis();
        long randomA = random.nextInt(1 << 12);
        long mostSignificant = (timestamp << 16) | 0x7000L | randomA;
        long leastSignificant = (random.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(mostSignificant, leastSignificant).toString();
    }
}
