package pl.wolfship.publication;

import java.util.UUID;

public record ArchivedPublication(
        UUID id,
        String listenerId,
        String eventType,
        int attempts
) {}
