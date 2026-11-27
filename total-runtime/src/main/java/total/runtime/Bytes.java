package total.runtime;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * An immutable byte sequence with bounds-checked reads. Reads past the end return empty instead of throwing.
 * Java callers create one with {@link #copyOf(byte[])} and read it back with {@link #toByteArray()}; both copy.
 */
public final class Bytes {
    private static final Bytes EMPTY = new Bytes(new byte[0]);

    private final byte[] data;

    /** Takes ownership of {@code data}. */
    private Bytes(byte[] data) {
        this.data = data;
    }

    public static Bytes copyOf(byte[] data) {
        Objects.requireNonNull(data, "data");
        return data.length == 0 ? EMPTY : new Bytes(data.clone());
    }

    /** Bytes with the given unsigned values. Throws {@link IllegalArgumentException} for a value outside 0-255. */
    public static Bytes of(int... values) {
        byte[] data = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            if (values[i] < 0 || values[i] > 255) {
                throw new IllegalArgumentException("byte value out of range 0-255: " + values[i]);
            }
            data[i] = (byte) values[i];
        }
        return new Bytes(data);
    }

    /** Bytes with the given unsigned values, or empty if any value is outside 0-255. */
    public static Optional<Bytes> fromList(List<Integer> values) {
        byte[] data = new byte[values.size()];
        int i = 0;
        for (int value : values) {
            if (value < 0 || value > 255) {
                return Optional.empty();
            }
            data[i++] = (byte) value;
        }
        return Optional.of(new Bytes(data));
    }

    public byte[] toByteArray() {
        return data.clone();
    }

    public int size() {
        return data.length;
    }

    public boolean isEmpty() {
        return data.length == 0;
    }

    private boolean fits(int offset, int length) {
        return offset >= 0 && offset <= data.length - length;
    }

    private int u8(int offset) {
        return data[offset] & 0xFF;
    }

    public Optional<Integer> getUint8(int offset) {
        return fits(offset, 1) ? Optional.of(u8(offset)) : Optional.empty();
    }

    public Optional<Integer> getUint16BE(int offset) {
        return fits(offset, 2) ? Optional.of(u8(offset) << 8 | u8(offset + 1)) : Optional.empty();
    }

    public Optional<Integer> getUint16LE(int offset) {
        return fits(offset, 2) ? Optional.of(u8(offset + 1) << 8 | u8(offset)) : Optional.empty();
    }

    public Optional<Integer> getInt32BE(int offset) {
        if (!fits(offset, 4)) {
            return Optional.empty();
        }
        return Optional.of(u8(offset) << 24 | u8(offset + 1) << 16 | u8(offset + 2) << 8 | u8(offset + 3));
    }

    public Optional<Integer> getInt32LE(int offset) {
        if (!fits(offset, 4)) {
            return Optional.empty();
        }
        return Optional.of(u8(offset + 3) << 24 | u8(offset + 2) << 16 | u8(offset + 1) << 8 | u8(offset));
    }

    public Optional<Long> getUint32BE(int offset) {
        return getInt32BE(offset).map(Integer::toUnsignedLong);
    }

    public Optional<Long> getUint32LE(int offset) {
        return getInt32LE(offset).map(Integer::toUnsignedLong);
    }

    /** The {@code length} bytes starting at {@code offset}, or empty if they do not all exist. */
    public Optional<Bytes> slice(int offset, int length) {
        if (length < 0 || !fits(offset, length)) {
            return Optional.empty();
        }
        return Optional.of(new Bytes(Arrays.copyOfRange(data, offset, offset + length)));
    }

    public Bytes concat(Bytes other) {
        byte[] result = Arrays.copyOf(data, data.length + other.data.length);
        System.arraycopy(other.data, 0, result, data.length, other.data.length);
        return new Bytes(result);
    }

    /** The unsigned values, each 0-255. */
    public List<Integer> toList() {
        List<Integer> values = new ArrayList<>(data.length);
        for (int i = 0; i < data.length; i++) {
            values.add(u8(i));
        }
        return ImmutableList.copyOf(values);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Bytes other && Arrays.equals(data, other.data);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(data);
    }

    @Override
    public String toString() {
        StringBuilder s = new StringBuilder("Bytes[");
        for (int i = 0; i < data.length; i++) {
            if (i > 0) {
                s.append(' ');
            }
            s.append(Character.forDigit(u8(i) >> 4, 16)).append(Character.forDigit(u8(i) & 0xF, 16));
        }
        return s.append(']').toString();
    }
}
