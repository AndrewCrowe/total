package accept;

String colorType(int code) {
    return switch (code) {
        case 0 -> "Grayscale";
        case 2, 6 -> "Color";
        case 3 -> "Indexed";
        case -1 -> "Negative";
        default -> "Grayscale with alpha";
    };
}

int command(String word) {
    switch (word) {
        case "start", "go" -> {
            return 1;
        }
        case "stop" -> {
            return 0;
        }
        default -> {
            return -1;
        }
    }
}

String bigNumber(long n) {
    return switch (n) {
        case 0 -> "zero";
        case 10000000000L -> "ten billion";
        default -> "other";
    };
}

int describeLong(long n) {
    switch (n) {
        case 1 -> {
            return 1;
        }
        default -> {
            return 2;
        }
    }
}

int bound(int n) {
    return switch (n) {
        case 0 -> 0;
        case val other -> other * 2;
    };
}

/** A switch whose subject is a call is evaluated once. */
String bucket(List<int> xs) {
    return switch (xs.size()) {
        case 0 -> "empty";
        case 1 -> "one";
        default -> "many";
    };
}

String firstWord(List<String> words) {
    return switch (words.first()) {
        case Some(val w) -> w;
        case None -> "";
    };
}

List<String> labels(List<int> codes) {
    return codes.map(c -> switch (c) {
        case 0 -> "zero";
        default -> "nonzero";
    });
}

int earlyReturns(Option<int> x, int y) {
    switch (x) {
        case Some(val v) -> {
            if (v > y) {
                return v;
            }
        }
        case None -> {
        }
    }
    return y;
}
