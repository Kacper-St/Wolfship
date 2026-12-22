package pl.wolfship.shipping.application.sla;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.wolfship.common.time.BusinessCalendar;
import pl.wolfship.shipping.domain.model.ServiceLevel;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class DeliveryPromiseCalculator {

    private final BusinessCalendar calendar;

    /**
     * Promises a delivery date counted in working days from the shipping day, so a shipment created after the
     * cutoff time or on a day off starts on the next working day. For example a shipment created on Friday at 16:00
     * ships on Monday, so {@code STANDARD} promises Wednesday and {@code EXPRESS} Tuesday.
     *
     * @param serviceLevel delivery speed bought by the sender
     * @return the promised delivery date in the business time zone
     */
    public LocalDate promiseFor(ServiceLevel serviceLevel) {
        return calendar.plusWorkingDays(calendar.shippingDay(), serviceLevel.getWorkingDays());
    }
}
