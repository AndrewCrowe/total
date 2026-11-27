package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import total.runtime.Result;
import total.runtime.Unit;

class ResultsTest {
    @Test
    void validationStepsPropagateErrors() {
        assertEquals(Result.ok(Unit.VALUE), Results.validate("12"));
        assertEquals(Result.err(new Empty()), Results.validate(""));
        assertEquals(Result.err(new TooLong(7, 6)), Results.validate("1234567"));
    }

    @Test
    void errorsWidenToTheSealedType() {
        assertEquals(Result.ok(42), Results.parse("42"));
        assertEquals(Result.err(new NotANumber("4x")), Results.parse("4x"));
        assertEquals(Result.err(new Empty()), Results.parse(""));
        assertEquals(Result.ok(5L), Results.parseSum("2", "3"));
        assertEquals(Result.err(new NotANumber("z")), Results.parseSum("2", "z"));
    }

    @Test
    void switchOverNestedPatterns() {
        assertEquals("ok 1", Results.explain(Result.ok(1)));
        assertEquals("empty", Results.explain(Result.err(new Empty())));
        assertEquals("too long: 9 > 6", Results.explain(Result.err(new TooLong(9, 6))));
        assertEquals("not a number: q", Results.explain(Result.err(new NotANumber("q"))));
    }

    @Test
    void resultOperations() {
        assertEquals(Result.err("not a number: x"), Results.messages("x"));
        assertEquals(70, Results.parsedOrDefault("7"));
        assertEquals(-1, Results.parsedOrDefault(""));
        assertEquals(Result.ok(8), Results.chain("7"));
        assertEquals(Result.err(new TooLong(7, 6)), Results.chain("999999"));
        assertEquals(Result.ok(3L), Results.widened(3));
        assertEquals(Result.err("negative"), Results.widened(-3));
    }
}
