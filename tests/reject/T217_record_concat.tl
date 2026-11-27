// expect: T217 at 7:23
package reject;

record Item(String name) {}

String describe(Item item) {
    return "item: " + item;
}
