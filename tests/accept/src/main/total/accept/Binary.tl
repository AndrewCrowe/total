package accept;

Bytes MAGIC = Bytes.of(0xCA, 0xFE, 0xBA, 0xBE);

Option<long> readHeader(Bytes data) {
    val magic = data.slice(0, 4)?;
    if (magic != MAGIC) {
        return None;
    }
    val version = data.getUint16BE(4)?;
    val size = data.getUint32LE(6)?;
    return Some(size + version);
}

int checksum(Bytes data) {
    return data.toList().reduce(0, (acc, b) -> acc + b) % 256;
}

Option<Bytes> fromValues(List<int> values) {
    return Bytes.fromList(values);
}

Bytes framed(Bytes payload) {
    return MAGIC.concat(payload);
}

boolean sameBytes(Bytes a, Bytes b) {
    return a.equals(b) && a == b && a.size() >= 0 && !a.isEmpty();
}

Option<int> reads(Bytes data) {
    val a = data.getUint8(0)?;
    val b = data.getUint16LE(0)?;
    val c = data.getInt32BE(0)?;
    val d = data.getInt32LE(0)?;
    val e = data.getUint32BE(0)?;
    return toInt(a + b + c + d + e);
}
