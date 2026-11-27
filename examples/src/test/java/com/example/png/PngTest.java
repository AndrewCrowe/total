package com.example.png;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import total.runtime.Bytes;
import total.runtime.Result;

class PngTest {
    /** A PNG signature and IHDR chunk, followed by a placeholder CRC. */
    static byte[] header(long width, long height, int bitDepth, int colorType, int interlace) {
        byte[] b = new byte[33];
        byte[] signature = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
        System.arraycopy(signature, 0, b, 0, 8);
        putUint32(b, 8, 13);
        b[12] = 'I';
        b[13] = 'H';
        b[14] = 'D';
        b[15] = 'R';
        putUint32(b, 16, width);
        putUint32(b, 20, height);
        b[24] = (byte) bitDepth;
        b[25] = (byte) colorType;
        b[26] = 0;
        b[27] = 0;
        b[28] = (byte) interlace;
        return b;
    }

    private static void putUint32(byte[] b, int offset, long value) {
        b[offset] = (byte) (value >>> 24);
        b[offset + 1] = (byte) (value >>> 16);
        b[offset + 2] = (byte) (value >>> 8);
        b[offset + 3] = (byte) value;
    }

    @Test
    void parsesAValidHeader() {
        Result<PngHeader, ParseError> r = Png.parseHeader(Bytes.copyOf(header(640, 480, 8, 6, 0)));
        assertEquals(Result.ok(new PngHeader(640, 480, 8, 6, 0)), r);
        assertEquals("Color", Png.colorTypeName(r.orElseThrow()));
        assertEquals(Result.ok(640L), Png.width(Bytes.copyOf(header(640, 480, 8, 6, 0))));
    }

    @Test
    void widthsUpToTheUnsigned31BitLimit() {
        assertEquals(Result.ok(2_147_483_647L), Png.width(Bytes.copyOf(header(2_147_483_647L, 1, 8, 0, 0))));
        assertEquals(Result.err("invalid width 2147483648 at byte 16"),
                Png.width(Bytes.copyOf(header(2_147_483_648L, 1, 8, 0, 0))));
    }

    @Test
    void reportsTheFirstProblemWithItsOffset() {
        assertEquals(Result.err(new ParseError("file too short for a PNG header", 3)),
                Png.parseHeader(Bytes.of(137, 80, 78)));
        byte[] notPng = header(1, 1, 8, 0, 0);
        notPng[1] = 'Q';
        assertEquals(Result.err(new ParseError("not a PNG file", 0)), Png.parseHeader(Bytes.copyOf(notPng)));
        assertEquals(Result.err(new ParseError("invalid bit depth 3", 24)),
                Png.parseHeader(Bytes.copyOf(header(1, 1, 3, 0, 0))));
        assertEquals(Result.err(new ParseError("invalid color type 5", 25)),
                Png.parseHeader(Bytes.copyOf(header(1, 1, 8, 5, 0))));
        assertEquals(Result.err(new ParseError("invalid height 0", 20)),
                Png.parseHeader(Bytes.copyOf(header(1, 0, 8, 0, 0))));
        assertEquals(Result.err(new ParseError("invalid interlace method 2", 28)),
                Png.parseHeader(Bytes.copyOf(header(1, 1, 8, 0, 2))));
    }

    @Test
    void javaCallerConvertsErrorsToExceptions(@TempDir Path dir) throws IOException, ImageFormatException {
        Path good = dir.resolve("good.png");
        Files.write(good, header(16, 16, 8, 2, 0));
        assertEquals(new PngHeader(16, 16, 8, 2, 0), PngFiles.readHeader(good));
        Path bad = dir.resolve("bad.png");
        Files.write(bad, new byte[] {1, 2, 3});
        ImageFormatException e = assertThrows(ImageFormatException.class, () -> PngFiles.readHeader(bad));
        assertEquals("file too short for a PNG header at byte 3", e.getMessage());
    }
}
