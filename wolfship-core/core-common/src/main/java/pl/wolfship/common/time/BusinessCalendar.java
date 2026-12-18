package pl.wolfship.common.time;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class BusinessCalendar {

    private final PolishPublicHolidays publicHolidays;
    private final BusinessTimeProperties properties;
    private final Clock clock;

    public LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), properties.zone());
    }

    public LocalDate nextWorkingDay(LocalDate date) {
        LocalDate next = date.plusDays(1);
        while (!isWorkingDay(next)) {
            next = next.plusDays(1);
        }
        return next;
    }

    /**
     * Moves the date forward by the given number of working days, skipping weekends and public holidays.
     *
     * @param date starting date, which itself is not counted
     * @param days number of working days to add
     * @return the working day reached after {@code days} working days
     */
    public LocalDate plusWorkingDays(LocalDate date, int days) {
        LocalDate result = date;
        for (int added = 0; added < days; added++) {
            result = nextWorkingDay(result);
        }
        return result;
    }

    /**
     * Returns the day from which the delivery promise is counted. A shipment created on a working day before
     * the cutoff time is shipped the same day; one created at or after the cutoff, or on a day off, is shipped
     * on the next working day.
     *
     * @return the business shipping day
     */
    public LocalDate shippingDay() {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), properties.zone());
        LocalDate today = now.toLocalDate();
        if (isWorkingDay(today) && now.toLocalTime().isBefore(properties.cutoff())) {
            return today;
        }
        return nextWorkingDay(today);
    }

    private boolean isWorkingDay(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek != DayOfWeek.SATURDAY
                && dayOfWeek != DayOfWeek.SUNDAY
                && !publicHolidays.holidaysOf(date.getYear()).contains(date);
    }
}
