// expect: T104 at 8:8
package reject;

sealed interface Color permits Red {}

record Red() implements Color {}

record Blue() implements Color {}
