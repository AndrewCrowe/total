// expect: T103 at 8:8
package reject;

sealed interface Tree permits Leaf, Branch {}

record Leaf(int value) implements Tree {}

record Branch(List<Tree> children) implements Tree {}
