// expect: T104 at 6:34
package reject;

record Base(int x) {}

record Derived(int y) implements Base {}
