package moe.derp.worldclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class ClockStyleTest {
    @Test public void nativeClockFallbackPreservesWeightForAllNewFaces() {
        for (int weight = 0; weight < ClockStyle.WEIGHTS.length; weight++) {
            for (int face = 4; face < ClockStyle.FACES.length; face++) {
                assertEquals(ClockStyle.nativeLayout(0, weight), ClockStyle.nativeLayout(face, weight));
            }
        }
    }

    @Test public void preserveSavedFacesAndAppendNewChoices() {
        assertArrayEquals(new String[]{"Sans", "Condensed", "Serif", "Mono",
                "Google Sans Flex", "Flex Rounded", "Nunito", "Outfit",
                "Manrope", "DM Sans", "Space Grotesk", "Exo 2"}, ClockStyle.FACES);
    }
}
