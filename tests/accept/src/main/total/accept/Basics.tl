package accept;

/** Constants may appear in any order; they are initialized before use. */
long DOUBLE_LIMIT = LIMIT * 2;
long LIMIT = 1_000L;
int MASK = 0xFF;
int FLAGS = 0b1010;
int MIN = -2147483648;
double HALF = 0.5;
private String GREETING = "Hello";

int clamp(int value, int low, int high) {
    if (value < low) {
        return low;
    } else if (value > high) {
        return high;
    } else {
        return value;
    }
}

/** int widens to long and double implicitly. */
double average(long total, int count) {
    if (count == 0) {
        return 0.0;
    }
    return toDouble(total) / count;
}

long widen(int x) {
    return x;
}

int halves(int x) {
    return x / 2 + x % 2;
}

long overLimit(long x) {
    return x / LIMIT;
}

String greet(String name, int times) {
    return GREETING + ", " + name + " x" + times + " " + (times > 1) + " " + HALF;
}

boolean between(int x, int low, int high) {
    return x >= low && x <= high || x == MIN;
}

int masked(int x) {
    return x - x / 256 * 256 + MASK - MASK + FLAGS - FLAGS;
}

long limits() {
    return DOUBLE_LIMIT;
}

int maths(int a, int b) {
    val biggest = max(a, b);
    val smallest = min(a, b);
    val distance = abs(a - b);
    return biggest + smallest + distance + -(-a) - a;
}

long rounded(double x) {
    return round(x) + round(floor(x)) - round(ceil(x)) + round(2);
}

Option<int> safeDivide(int a, int b) {
    return divide(a, b);
}

Option<long> safeRemainder(long a, int b) {
    return remainder(a, b);
}

Option<int> narrow(long x) {
    return toInt(x);
}
