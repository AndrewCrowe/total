package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TextTest {
    @Test
    void stringOperations() {
        assertEquals(Optional.of("inner"), Text.between("a[inner]b", "[", "]"));
        assertEquals(Optional.empty(), Text.between("a[inner", "[", "]"));
        assertEquals(List.of("a", "b", "", "c"), Text.fields(" a, b ,, c"));
        assertEquals("ABC!4bc", Text.shout("aBc"));
        assertTrue(Text.affixes("abmyz"));
        assertFalse(Text.affixes("abyz"));
        assertEquals("a-b", Text.joined(List.of("a", "b")));
        assertEquals(Optional.of(10_000_000_000L), Text.parseBig("10000000000"));
    }

    @Test
    void escapesAndUnicodeSurvive() {
        assertEquals("tab\tquote\" backslash\\ newline\n unicode é snowman ☃", Text.escapes());
    }

    @Test
    void caseConversionIgnoresTheDefaultLocale() {
        java.util.Locale saved = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr"));
            assertEquals("TITLE!title", Text.shout("title"));
        } finally {
            java.util.Locale.setDefault(saved);
        }
    }
}
