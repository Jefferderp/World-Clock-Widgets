package moe.derp.worldclock;

import java.time.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ZoneTest {
    static final Instant NOW = Instant.parse("2026-12-31T10:30:00Z");
    static final ZoneId NY = ZoneId.of("America/New_York");

    @Test public void compareCalendarDatesNotElapsedHours() {
        ZoneId island = ZoneId.of("Pacific/Kiritimati");
        ZoneId hawaii = ZoneId.of("Pacific/Honolulu");
        assertEquals("Tomorrow", Zones.day(NOW, NY, island));
        assertEquals("Today", Zones.day(NOW, NY, hawaii));
        assertEquals("Yesterday", Zones.day(NOW, island, hawaii));
        Instant midnight = Instant.parse("2026-03-08T05:00:00Z");
        assertEquals("Tomorrow", Zones.day(midnight.minusSeconds(1), NY, ZoneOffset.UTC));
        assertEquals("Today", Zones.day(midnight, NY, ZoneOffset.UTC));
    }

    @Test public void moreThanOneCalendarDayApart() {
        ZoneId east = ZoneId.of("Pacific/Kiritimati");
        ZoneId west = ZoneId.of("Pacific/Pago_Pago");
        assertEquals("In 2 days", Zones.day(NOW, west, east));
        assertEquals("2 days ago", Zones.day(NOW, east, west));
        assertEquals("+2500", Zones.delta(NOW, west, east));
    }

    @Test public void searchByCityCodeOrQuarterHour() {
        String key = ZonePicker.fold("Kathmandu, Nepal Asia/Kathmandu NPT UTC+05:45");
        assertTrue(ZonePicker.matches(key, "nepal kath"));
        assertTrue(ZonePicker.matches(key, "+0545"));
        assertTrue(ZonePicker.matches(key, "utc+5:45"));
        assertFalse(ZonePicker.matches(key, "-0545"));
        assertTrue(ZonePicker.matches(ZonePicker.fold("São Paulo, Brazil"), "sao paulo"));
    }

    @Test public void automaticSizeFillsBothRowsOnMoto() {
        ClockFit fit = new ClockFit(0, 0, 218, 123, 2.5f, 5, .75f);
        assertEquals(212f, fit.time * 2.5f, .1f);
        assertEquals(212f, fit.info * 5, .1f);
    }

    @Test public void autoFillsCornersEvenWithAmPm() {
        ClockFit fit = new ClockFit(0, 0, 218, 123, 4.3f, 5, .75f);
        assertTrue(fit.inset <= 6);
        assertEquals(123, 2 * fit.inset + fit.gap + (fit.time + fit.info) * .75f, .01f);
        assertTrue(new ClockFit(0, 0, 100, 300, 2.5f, 5, .75f).gap < 40);
    }

    @Test public void autoRespectsShortCellsAndManualSizes() {
        ClockFit fit = new ClockFit(0, 0, 218, 54, 2.5f, 5, .75f);
        assertTrue(fit.time > 0 && fit.info > 0);
        assertTrue(.75f * (fit.time + fit.info) <= 50);
        ClockFit manual = new ClockFit(40, 16, 218, 123, 2.5f, 5, .75f);
        assertEquals(40, manual.time, .01f);
        assertEquals(16, manual.info, .01f);
    }

    @Test public void smallCellsDoNotCrushTheClock() {
        assertEquals(14f, ClockFit.label(32, 0), .1f);
        assertEquals(21f, ClockFit.label(32, 21), .1f);
        ClockFit fit = new ClockFit(72, 28, 50, 40, 5, 6, 1.3f);
        assertTrue(fit.time * 5 <= 44.01f);
        assertTrue(fit.info * 6 <= 44.01f);
        assertTrue((fit.time + fit.info) * 1.3f <= 36.01f);
        assertTrue(fit.time > 0 && fit.info > 0);
    }

    @Test public void customMinuteBoundaryIsStrictlyInTheFuture() {
        assertEquals(NOW.plusSeconds(60), Zones.nextMinute(NOW));
        assertEquals(NOW, Zones.nextMinute(NOW.minusMillis(1)));
        assertEquals(NOW.plusSeconds(60), Zones.nextMinute(NOW.plusSeconds(59)));
    }

    @Test public void fractionalOffsets() {
        ZoneId nepal = ZoneId.of("Asia/Kathmandu");
        ZoneId india = ZoneId.of("Asia/Kolkata");
        assertEquals("-0015", Zones.delta(NOW, nepal, india));
        assertEquals("+1045", Zones.delta(NOW, NY, nepal));
    }

    @Test public void staggeredDST() {
        ZoneId london = ZoneId.of("Europe/London");
        Instant spring = Instant.parse("2026-03-08T07:00:00Z");
        assertEquals("+0500", Zones.delta(spring.minusSeconds(1), NY, london));
        assertEquals("+0400", Zones.delta(spring, NY, london));
        assertEquals("EST", Zones.code(spring.minusSeconds(1), NY));
        assertEquals("EDT", Zones.code(spring, NY));
        assertEquals("BST", Zones.code(Instant.parse("2026-06-02T12:00:00Z"), london));
        assertEquals("JST", Zones.code(NOW, ZoneId.of("Asia/Tokyo")));
    }

    @Test public void allLabelsAreThreeLetters() {
        for (String id : ZoneId.getAvailableZoneIds()) {
            assertTrue(id, Zones.code(NOW, ZoneId.of(id)).matches("[A-Z]{3}"));
        }
    }

    @Test public void tomorrowAndYesterdayMustNotWrap() {
        ZoneId island = ZoneId.of("Pacific/Kiritimati");
        ZoneId hawaii = ZoneId.of("Pacific/Honolulu");
        assertEquals("+1900", Zones.delta(NOW, NY, island));
        assertEquals("+2400", Zones.delta(NOW, hawaii, island));
        assertEquals("-2400", Zones.delta(NOW, island, hawaii));
        assertEquals("+0000", Zones.delta(NOW, NY, NY));
    }
}
