package com.mintmachine.octoutility.rig;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

/** How much Air the refill takes from each source (no game needed). */
class AirRefillTest {
    @Test
    void takesFromTheFirstSourcesUntilTheRigIsFull() {
        // Rig 895 of 900: 5 wanted, the first source gives 3, the second 2
        assertArrayEquals(new int[] {3, 2, 0}, AirRefill.plan(895, 900, 10, new int[] {3, 50, 50}));
    }

    @Test
    void neverMovesMoreThanThePerSecondLimit() {
        assertArrayEquals(new int[] {10, 0}, AirRefill.plan(0, 900, 10, new int[] {500, 500}));
        assertArrayEquals(new int[] {4, 6}, AirRefill.plan(0, 900, 10, new int[] {4, 500}));
    }

    @Test
    void aFullRigTakesNothing() {
        assertArrayEquals(new int[] {0, 0}, AirRefill.plan(900, 900, 10, new int[] {100, 100}));
        assertArrayEquals(new int[] {0}, AirRefill.plan(1000, 900, 10, new int[] {100}));
    }

    @Test
    void emptyOrOddSourcesGiveNothing() {
        assertArrayEquals(new int[] {0, 0, 7}, AirRefill.plan(0, 900, 7, new int[] {0, -3, 20}));
        assertArrayEquals(new int[] {}, AirRefill.plan(0, 900, 7, new int[] {}));
        assertArrayEquals(new int[] {0}, AirRefill.plan(0, 900, 0, new int[] {20}));
    }
}
