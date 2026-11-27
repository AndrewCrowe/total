package com.example.png;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import total.runtime.Bytes;

/** Ordinary Java that reads a file and calls the Total parser. The I/O stays here, on the Java side. */
public final class PngFiles {
    private PngFiles() {}

    public static PngHeader readHeader(Path file) throws IOException, ImageFormatException {
        Bytes bytes = Bytes.copyOf(Files.readAllBytes(file));
        return Png.parseHeader(bytes)
                .orElseThrow(e -> new ImageFormatException(e.message() + " at byte " + e.offset()));
    }
}
