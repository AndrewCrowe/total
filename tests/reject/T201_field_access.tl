// expect: T201 at 7:17
package reject;

record Item(String name, int count) {}

int count(Item item) {
    return item.count;
}
