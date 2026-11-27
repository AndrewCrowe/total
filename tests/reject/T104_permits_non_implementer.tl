// expect: T104 at 4:38
package reject;

sealed interface Animal permits Dog, Cat {}

record Dog(String name) implements Animal {}

record Cat(String name) {}
