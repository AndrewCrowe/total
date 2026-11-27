package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import total.runtime.Bytes;

class BinaryTest {
    @Test
    void boundsCheckedReads() {
        Bytes data = Bytes.of(0xCA, 0xFE, 0xBA, 0xBE, 0x00, 0x02, 0x10, 0x00, 0x00, 0x00);
        assertEquals(Optional.of(18L), Binary.readHeader(data));
        assertEquals(Optional.empty(), Binary.readHeader(Bytes.of(0xCA, 0xFE, 0xBA, 0xBE, 0x00)));
        assertEquals(Optional.empty(), Binary.readHeader(Bytes.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)));
    }

    @Test
    void bytesOperations() {
        assertEquals(6, Binary.checksum(Bytes.of(1, 2, 3)));
        assertEquals(Optional.of(Bytes.of(1, 255)), Binary.fromValues(List.of(1, 255)));
        assertEquals(Optional.empty(), Binary.fromValues(List.of(256)));
        assertEquals(Bytes.of(0xCA, 0xFE, 0xBA, 0xBE, 7), Binary.framed(Bytes.of(7)));
        assertTrue(Binary.sameBytes(Bytes.of(1), Bytes.copyOf(new byte[] {1})));
        assertFalse(Binary.sameBytes(Bytes.of(1), Bytes.of(2)));
        assertEquals(Optional.empty(), Binary.reads(Bytes.of(1, 2, 3)));
    }
}
