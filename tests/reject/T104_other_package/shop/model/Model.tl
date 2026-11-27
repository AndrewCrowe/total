// expect: T104 at 6:45
package shop.model;

import shop.errors.OrderError;

record BadAddress(String reason) implements OrderError {}
