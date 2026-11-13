package pl.wolfship.tracking.application;

import pl.wolfship.tracking.api.dto.TrackingEventResponse;

import java.util.List;

public interface TrackingService {
    void recordEvent(TrackingEventCommand command);
    List<TrackingEventResponse> getHistory(String trackingNumber);
}