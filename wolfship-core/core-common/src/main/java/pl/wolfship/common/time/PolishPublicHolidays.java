package pl.wolfship.common.time;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.Month;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
class PolishPublicHolidays {

    private static final int CHRISTMAS_EVE_HOLIDAY_SINCE = 2025;
    private static final int EASTER_MONDAY_OFFSET = 1;
    private static final int PENTECOST_OFFSET = 49;
    private static final int CORPUS_CHRISTI_OFFSET = 60;

    /**
     * Returns the statutory public holidays in Poland for the given year: fixed-date holidays, Christmas Eve
     * from 2025 on, and the movable holidays derived from Easter Sunday, which is computed with the anonymous
     * Gregorian algorithm.
     *
     * @param year calendar year
     * @return the holiday dates of the year
     */
    Set<LocalDate> holidaysOf(int year) {
        LocalDate easter = easterSunday(year);
        Set<LocalDate> holidays = new HashSet<>(List.of(
                LocalDate.of(year, Month.JANUARY, 1),
                LocalDate.of(year, Month.JANUARY, 6),
                LocalDate.of(year, Month.MAY, 1),
                LocalDate.of(year, Month.MAY, 3),
                LocalDate.of(year, Month.AUGUST, 15),
                LocalDate.of(year, Month.NOVEMBER, 1),
                LocalDate.of(year, Month.NOVEMBER, 11),
                LocalDate.of(year, Month.DECEMBER, 25),
                LocalDate.of(year, Month.DECEMBER, 26),
                easter,
                easter.plusDays(EASTER_MONDAY_OFFSET),
                easter.plusDays(PENTECOST_OFFSET),
                easter.plusDays(CORPUS_CHRISTI_OFFSET)
        ));
        if (year >= CHRISTMAS_EVE_HOLIDAY_SINCE) {
            holidays.add(LocalDate.of(year, Month.DECEMBER, 24));
        }
        return Set.copyOf(holidays);
    }

    private LocalDate easterSunday(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = (h + l - 7 * m + 114) % 31 + 1;
        return LocalDate.of(year, month, day);
    }
}
