package shop.errors;

sealed interface OrderError permits OutOfStock {}

record OutOfStock(String sku) implements OrderError {}
