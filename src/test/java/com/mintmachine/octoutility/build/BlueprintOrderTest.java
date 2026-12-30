package com.mintmachine.octoutility.build;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;

/** Build order: bottom layer first, rows along X then Z, hanging blocks after everything else. */
class BlueprintOrderTest {
    private static Blueprint.Target at(int x, int y, int z, boolean deferred) {
        return new Blueprint.Target(new BlockPos(x, y, z), null, null, null, deferred, false);
    }

    @Test
    void layersThenRowsThenHangingBlocks() {
        Blueprint.Target torch = at(0, 0, 0, true);
        Blueprint.Target high = at(0, 5, 0, false);
        Blueprint.Target lowFar = at(0, 1, 3, false);
        Blueprint.Target lowNearEast = at(2, 1, 0, false);
        Blueprint.Target lowNear = at(1, 1, 0, false);
        List<Blueprint.Target> list = new ArrayList<>(List.of(torch, high, lowFar, lowNearEast, lowNear));
        list.sort(Blueprint.ORDER);
        assertEquals(List.of(lowNear, lowNearEast, lowFar, high, torch), list);
    }

    @Test
    void statesSurviveTheRoundTrip() {
        for (BuildState s : BuildState.values()) {
            assertEquals(s, BuildState.of(s.ordinal()));
        }
        assertEquals(BuildState.OFF, BuildState.of(-1));
        assertEquals(BuildState.OFF, BuildState.of(999));
    }
}
