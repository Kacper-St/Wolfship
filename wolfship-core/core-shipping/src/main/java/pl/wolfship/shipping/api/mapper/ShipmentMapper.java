package pl.wolfship.shipping.api.mapper;

import pl.wolfship.shipping.api.dto.AddressDto;
import pl.wolfship.shipping.api.dto.CourierStopResponse;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentCourierStop;
import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.ZipCode;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ZipCode.class)
public interface ShipmentMapper {

    @Mapping(target = "zipCode", expression = "java(new ZipCode(dto.zipCode()))")
    @Mapping(target = "coordinates", ignore = true)
    Address toEntity(AddressDto dto);

    @Mapping(target = "zipCode", source = "zipCode.value")
    AddressDto toDto(Address address);

    @Mapping(target = "trackingNumber", source = "trackingNumber.value")
    @Mapping(target = "weightGrams", source = "weight.grams")
    @Mapping(target = "declaredValue", source = "declaredValue.amount")
    @Mapping(target = "price", source = "price.amount")
    @Mapping(target = "currency", source = "price.currency")
    @Mapping(target = "labelDownloadUrl",
            expression = "java(\"/api/v1/shipments/\" + shipment.getTrackingNumber() + \"/label\")")
    ShipmentResponse toResponse(Shipment shipment);

    default CourierStopResponse toStopResponse(Shipment shipment, ShipmentCourierStop stop) {
        Address address = switch (stop.getStopAddress()) {
            case SENDER -> shipment.getSenderAddress();
            case RECEIVER -> shipment.getReceiverAddress();
        };
        return new CourierStopResponse(
                shipment.getTrackingNumber().value(),
                stop.getStopAddress(),
                address.fullName(),
                address.phoneNumber(),
                address.streetLine(),
                address.cityLine());
    }
}
