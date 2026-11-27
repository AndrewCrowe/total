// expect: T203 at 7:17
package reject;

record Item(String name) {}

String describe(Item item) {
    return item.toString();
}
