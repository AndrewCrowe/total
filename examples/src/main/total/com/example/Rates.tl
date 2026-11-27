package com.example;

long BASIS_POINTS_PER_UNIT = 10_000L;

/** Adds {@code basisPoints} hundredths of a percent to {@code amount}, rounding half up. */
long applyBasisPoints(long amount, int basisPoints) {
    long increase = (amount * basisPoints + BASIS_POINTS_PER_UNIT / 2) / BASIS_POINTS_PER_UNIT;
    return amount + increase;
}
