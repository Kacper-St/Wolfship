package com.example.backend.shipping.api.mapper;

import com.example.backend.shipping.api.dto.AddressDto;
import com.example.backend.shipping.api.dto.ShipmentRequest;
import com.example.backend.shipping.api.dto.ShipmentResponse;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.valueobject.Address;
import com.example.backend.shipping.domain.model.valueobject.Money;
import com.example.backend.shipping.domain.model.valueobject.ZipCode;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = {Money.class, ZipCode.class})
public interface ShipmentMapper {

    @Mapping(target = "zipCode", expression = "java(new ZipCode(dto.getZipCode()))")
    @Mapping(target = "coordinates", ignore = true)
    Address toEntity(AddressDto dto);

    @Mapping(target = "zipCode", source = "zipCode.value")
    AddressDto toDto(Address address);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "trackingNumber", ignore = true)
    @Mapping(target = "senderId", ignore = true)
    @Mapping(target = "courierId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "price", expression = "java(Money.ofPln(request.getSize().getBasePrice()))")
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "labelUrl", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "pickedUpAt", ignore = true)
    @Mapping(target = "deliveredAt", ignore = true)
    @Mapping(target = "cancelledAt", ignore = true)
    Shipment toEntity(ShipmentRequest request);

    @Mapping(target = "trackingNumber", source = "trackingNumber.value")
    @Mapping(target = "price", source = "price.amount")
    @Mapping(target = "currency", source = "price.currency")
    @Mapping(target = "labelDownloadUrl",
            expression = "java(\"/api/v1/shipments/\" + shipment.getTrackingNumber() + \"/label\")")
    ShipmentResponse toResponse(Shipment shipment);
}