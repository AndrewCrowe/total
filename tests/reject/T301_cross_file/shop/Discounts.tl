// expect: T301 at 5:12
package shop;

long discounted(long cents) {
    return Prices.price(cents - 1);
}
