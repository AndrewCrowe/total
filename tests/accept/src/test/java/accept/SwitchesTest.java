package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SwitchesTest {
    @Test
    void constantSwitches() {
        assertEquals("Grayscale", Switches.colorType(0));
        assertEquals("Color", Switches.colorType(6));
        assertEquals("Indexed", Switches.colorType(3));
        assertEquals("Negative", Switches.colorType(-1));
        assertEquals("Grayscale with alpha", Switches.colorType(4));
        assertEquals(1, Switches.command("go"));
        assertEquals(0, Switches.command("stop"));
        assertEquals(-1, Switches.command("?"));
        assertEquals("ten billion", Switches.bigNumber(10_000_000_000L));
        assertEquals("zero", Switches.bigNumber(0));
        assertEquals("other", Switches.bigNumber(5));
        assertEquals(1, Switches.describeLong(1));
        assertEquals(2, Switches.describeLong(9));
        assertEquals(10, Switches.bound(5));
        assertEquals(0, Switches.bound(0));
    }

    @Test
    void otherSwitches() {
        assertEquals("many", Switches.bucket(List.of(1, 2)));
        assertEquals("one", Switches.bucket(List.of(1)));
        assertEquals("first", Switches.firstWord(List.of("first", "second")));
        assertEquals("", Switches.firstWord(List.of()));
        assertEquals(List.of("zero", "nonzero"), Switches.labels(List.of(0, 5)));
        assertEquals(9, Switches.earlyReturns(Optional.of(9), 3));
        assertEquals(3, Switches.earlyReturns(Optional.of(1), 3));
        assertEquals(3, Switches.earlyReturns(Optional.empty(), 3));
    }
}
