package dk.simwir.musicbox.logging;

import java.util.UUID;

public record Packet<T>(String correlationId, T payload) {
    public Packet(T payload) {
        this(UUID.randomUUID().toString().substring(0, 8), payload);
    }
}
