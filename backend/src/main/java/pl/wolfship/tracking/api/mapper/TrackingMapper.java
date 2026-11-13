package pl.wolfship.tracking.api.mapper;

import pl.wolfship.tracking.api.dto.TrackingEventResponse;
import pl.wolfship.tracking.domain.model.TrackingEvent;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TrackingMapper {
    TrackingEventResponse toResponse(TrackingEvent event);
}