package net.exylia.exyliaGraves.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HandoffsTest {

    @Test
    void contentsStillOnTheirWayWhenThePluginStopsAreHandedOverOnce() {
        Handoffs handoffs = new Handoffs();
        List<String> done = new ArrayList<>();
        Runnable arrived = handoffs.begin(() -> done.add("arrived, stored")).once(() -> done.add("arrived"));
        Runnable late = handoffs.begin(() -> done.add("late, stored")).once(() -> done.add("late"));

        arrived.run();
        handoffs.stop();
        // A task that somehow still runs, or a second stop, hands nothing over again.
        late.run();
        arrived.run();
        handoffs.stop();

        assertEquals(List.of("arrived", "late, stored"), done);
    }

    @Test
    void oneOfTwoEqualStacksKeptLeavesTheOtherInTheGrave() {
        List<String> grave = new ArrayList<>(List.of("totem", "sword"));
        GravesService.withoutKept(grave, List.of("totem"), List.of("totem", "totem", "sword"));
        assertEquals(List.of("totem", "sword"), grave);
    }

    @Test
    void aStackThatStaysWithThePlayerIsNotInTheGraveToo() {
        List<String> grave = new ArrayList<>(List.of("totem", "totem", "sword"));
        GravesService.withoutKept(grave, List.of("totem"), List.of("totem", "totem", "sword"));
        assertEquals(List.of("totem", "sword"), grave);

        // An inventory another plugin already emptied says nothing: keeping wins.
        List<String> unknown = new ArrayList<>(List.of("sword"));
        GravesService.withoutKept(unknown, List.of("sword"), List.of());
        assertEquals(List.of(), unknown);
    }
}
