package com.example.png;

/** Why the header could not be read, and the byte offset where the problem was found. */
record ParseError(String message, int offset) {}

/** The fields of a PNG file's IHDR chunk. */
record PngHeader(long width, long height, int bitDepth, int colorType, int interlace) {}

Bytes SIGNATURE = Bytes.of(137, 80, 78, 71, 13, 10, 26, 10);
Bytes IHDR = Bytes.of(73, 72, 68, 82);
Set<int> VALID_BIT_DEPTHS = Set.of(1, 2, 4, 8, 16);
Set<int> VALID_COLOR_TYPES = Set.of(0, 2, 3, 4, 6);
long MAX_DIMENSION = 2_147_483_647L;

/** Parses the signature and IHDR chunk at the start of a PNG file. */
Result<PngHeader, ParseError> parseHeader(Bytes input) {
    if (input.size() < 29) {
        fail ParseError("file too short for a PNG header", input.size());
    }
    val signature = input.slice(0, 8).orErr(ParseError("missing signature", 0))?;
    if (signature != SIGNATURE) {
        fail ParseError("not a PNG file", 0);
    }
    val chunkLength = readUint32(input, 8)?;
    if (chunkLength != 13) {
        fail ParseError("IHDR chunk must have length 13, not " + chunkLength, 8);
    }
    val chunkType = input.slice(12, 4).orErr(ParseError("missing chunk type", 12))?;
    if (chunkType != IHDR) {
        fail ParseError("first chunk must be IHDR", 12);
    }
    val width = readUint32(input, 16)?;
    val height = readUint32(input, 20)?;
    val bitDepth = readUint8(input, 24)?;
    val colorType = readUint8(input, 25)?;
    val compression = readUint8(input, 26)?;
    val filter = readUint8(input, 27)?;
    val interlace = readUint8(input, 28)?;
    validate(width, height, bitDepth, colorType, interlace)?;
    if (compression != 0 || filter != 0) {
        fail ParseError("unknown compression or filter method", 26);
    }
    return Ok(PngHeader(width, height, bitDepth, colorType, interlace));
}

/** A name for the header's color type. */
String colorTypeName(PngHeader header) {
    return switch (header.colorType()) {
        case 0 -> "Grayscale";
        case 2, 6 -> "Color";
        case 3 -> "Indexed";
        default -> "Grayscale with alpha";
    };
}

/** The image width, or the parse error's message. */
Result<long, String> width(Bytes bytes) {
    switch (parseHeader(bytes)) {
        case Ok(val header) -> {
            return Ok(header.width());
        }
        case Err(ParseError(val message, val offset)) -> {
            fail message + " at byte " + offset;
        }
    }
}

private Result<long, ParseError> readUint32(Bytes input, int offset) {
    return input.getUint32BE(offset).orErr(ParseError("truncated", offset));
}

private Result<int, ParseError> readUint8(Bytes input, int offset) {
    return input.getUint8(offset).orErr(ParseError("truncated", offset));
}

private Result<Unit, ParseError> validate(long width, long height, int bitDepth, int colorType, int interlace) {
    if (width == 0 || width > MAX_DIMENSION) {
        fail ParseError("invalid width " + width, 16);
    }
    if (height == 0 || height > MAX_DIMENSION) {
        fail ParseError("invalid height " + height, 20);
    }
    if (!VALID_BIT_DEPTHS.contains(bitDepth)) {
        fail ParseError("invalid bit depth " + bitDepth, 24);
    }
    if (!VALID_COLOR_TYPES.contains(colorType)) {
        fail ParseError("invalid color type " + colorType, 25);
    }
    if (interlace > 1) {
        fail ParseError("invalid interlace method " + interlace, 28);
    }
    return Ok();
}
