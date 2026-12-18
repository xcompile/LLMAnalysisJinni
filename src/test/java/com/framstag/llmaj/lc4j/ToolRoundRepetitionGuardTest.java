package com.framstag.llmaj.lc4j;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ToolRoundRepetitionGuardTest {

    private static List<ToolExecutionRequest> round(String argument) {
        return List.of(ToolExecutionRequest.builder()
                .id(argument + System.nanoTime())
                .name("readFile")
                .arguments("{\"path\":\"" + argument + "\"}")
                .build());
    }

    private static boolean stallsAtLastRound(String... arguments) {
        ToolRoundRepetitionGuard guard = new ToolRoundRepetitionGuard();

        for (int i = 0; i < arguments.length - 1; i++) {
            assertFalse(guard.record(round(arguments[i])).isPresent(), "stalled early at round " + (i + 1));
        }

        return guard.record(round(arguments[arguments.length - 1])).isPresent();
    }

    @Test
    void threeIdenticalRoundsStall() {
        assertTrue(stallsAtLastRound("a", "a", "a"));
    }

    @Test
    void twoIdenticalRoundsDoNotStall() {
        assertFalse(stallsAtLastRound("a", "a"));
    }

    @Test
    void aDifferentRoundResetsTheIdenticalCount() {
        assertFalse(stallsAtLastRound("a", "a", "b", "a", "a"));
    }

    @Test
    void anAlternatingPairStallsAtTheFifthRound() {
        assertTrue(stallsAtLastRound("a", "b", "a", "b", "a"));
    }

    @Test
    void anAlternatingPairBelowTheBoundDoesNotStall() {
        assertFalse(stallsAtLastRound("a", "b", "a", "b"));
    }

    @Test
    void aTripletStallsAtTheSeventhRound() {
        assertTrue(stallsAtLastRound("a", "b", "c", "a", "b", "c", "a"));
    }

    @Test
    void aTripletBelowTheBoundDoesNotStall() {
        assertFalse(stallsAtLastRound("a", "b", "c", "a", "b", "c"));
    }

    @Test
    void aDifferentRoundResetsTheTripletCount() {
        assertFalse(stallsAtLastRound("a", "b", "c", "a", "b", "d", "a", "b", "c"));
    }

    @Test
    void aLongerCycleDoesNotStall() {
        // Period 4 is not recognised; the tool round bound catches such a loop instead.
        assertFalse(stallsAtLastRound("a", "b", "c", "d", "a", "b", "c", "d", "a"));
    }

    @Test
    void theCallIdIsNotPartOfTheSignature() {
        // round() issues a new id for every call, as a server does.
        assertTrue(stallsAtLastRound("a", "a", "a"));
    }
}
