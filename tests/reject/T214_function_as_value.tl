// expect: T214 at 9:19
package reject;

int twice(int x) {
    return x * 2;
}

List<int> doubled(List<int> xs) {
    return xs.map(twice);
}
