package shop;

long price(long cents) {
    return Discounts.discounted(cents) + 1;
}
