package moe.derp.worldclock;

import java.time.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ZoneTest {
    static final Instant NOW = Instant.parse("2026-12-31T10:30:00Z");
    static final ZoneId NY = ZoneId.of("America/New_York");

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
