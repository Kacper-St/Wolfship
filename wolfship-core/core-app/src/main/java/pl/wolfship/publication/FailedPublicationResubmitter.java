package pl.wolfship.publication;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class FailedPublicationResubmitter {

    private final FailedEventPublications failedEventPublications;
    private final EventPublicationArchive eventPublicationArchive;
    private final EventPublicationProperties properties;
    private final Clock clock;

    /**
     * Delivers failed event publications to their listeners again. A publication fails when its listener throws,
     * or when the staleness monitor finds it stuck after a process crash. Without this, it would wait for a restart.
     * Repeated delivery is safe because the listeners are idempotent.
     * <p>
     * Publications that used up their resubmission attempts are first moved to the archive and reported, because
     * Modulith takes failed publications oldest first in batches, so permanently failing ones would otherwise fill
     * every batch and block newer publications. An archived publication can be restored once its cause is fixed.
     */
    @Scheduled(fixedDelayString = "${app.event-publications.resubmit-interval}")
    void resubmitFailedPublications() {
        archiveExhaustedPublications();
        failedEventPublications.resubmit(ResubmissionOptions.defaults()
                .withMinAge(properties.minAge())
                .withBatchSize(properties.batchSize()));
    }

    private void archiveExhaustedPublications() {
        for (ArchivedPublication publication : eventPublicationArchive.archiveExhausted(
                properties.maxAttempts(), Instant.now(clock))) {
            log.error("Event publication {} of {} for listener {} archived after {} failed attempts",
                    publication.id(), publication.eventType(), publication.listenerId(), publication.attempts());
        }
    }
}
