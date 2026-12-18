package pl.wolfship.common.time;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BusinessCalendar")
class BusinessCalendarTest {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Warsaw");
    private static final LocalTime CUTOFF = LocalTime.of(15, 0);

    @ParameterizedTest(name = "created {0} in Warsaw ships on {1}")
    @CsvSource({
            "2026-06-03T14:59, 2026-06-03",
            "2026-06-03T15:00, 2026-06-05",
            "2026-12-18T16:00, 2026-12-21",
            "2026-12-23T16:00, 2026-12-28",
            "2026-06-03T00:30, 2026-06-03"
    })
    @DisplayName("ships before cutoff on working days, otherwise on the next working day")
    void shipsOnBusinessShippingDay(LocalDateTime businessTime, LocalDate expectedShippingDay) {
        BusinessCalendar calendar = calendarAt(businessTime);

        assertThat(calendar.shippingDay()).isEqualTo(expectedShippingDay);
    }

    @Test
    @DisplayName("adds working days skipping holidays and weekends")
    void addsWorkingDaysSkippingDaysOff() {
        BusinessCalendar calendar = calendarAt(LocalDateTime.of(2026, 6, 3, 12, 0));

        assertThat(calendar.plusWorkingDays(LocalDate.of(2026, 6, 3), 2)).isEqualTo(LocalDate.of(2026, 6, 8));
    }

    private BusinessCalendar calendarAt(LocalDateTime businessTime) {
        Clock clock = Clock.fixed(businessTime.atZone(BUSINESS_ZONE).toInstant(), ZoneOffset.UTC);
        return new BusinessCalendar(
                new PolishPublicHolidays(),
                new BusinessTimeProperties(BUSINESS_ZONE, CUTOFF),
                clock
        );
    }
}
