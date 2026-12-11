package pl.wolfship.publication;

import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FailedPublicationResubmitter {

    private final FailedEventPublications failedEventPublications;
    private final EventPublicationProperties properties;

    /**
     * Delivers failed event publications to their listeners again. A publication fails when its listener throws,
     * or when the staleness monitor finds it stuck after a process crash. Without this, it would wait for a restart.
     * Repeated delivery is safe because the listeners are idempotent. Publications are resubmitted until they
     * succeed, without an age limit, because Modulith applies a resubmission filter only after taking a batch,
     * so old abandoned publications would block newer ones.
     */
    @Scheduled(fixedDelayString = "${app.event-publications.resubmit-interval}")
    void resubmitFailedPublications() {
        failedEventPublications.resubmit(ResubmissionOptions.defaults()
                .withMinAge(properties.minAge())
                .withBatchSize(properties.batchSize()));
    }
}
