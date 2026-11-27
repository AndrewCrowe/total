// expect: T207 at 7:13
package reject;

int pick(boolean flag) {
    val result = 1;
    if (flag) {
        val result = 2;
        return result;
    }
    return result;
}
