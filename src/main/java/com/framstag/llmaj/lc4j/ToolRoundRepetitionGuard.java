package com.framstag.llmaj.lc4j;

import dev.langchain4j.agent.tool.ToolExecutionRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Recognises a tool loop that no longer makes progress: the model re-requests tool calls whose
 * results are already in the conversation.
 * <p>
 * Cycles of up to three rounds are recognised: the same round again and again (A A A), an
 * alternating pair of rounds (A B A B A) and a cycling triplet (A B C A B C A), in which no
 * round is identical to the one before it. Left alone, any of them burns the whole tool round
 * bound and the attempt is rejected, attempt after attempt.
 */
final class ToolRoundRepetitionGuard {

    /**
     * How many consecutive identical rounds stop the tool loop.
     */
    static final int MAX_IDENTICAL_ROUNDS = 3;

    /**
     * How many consecutive rounds alternating between two signatures stop the tool loop.
     */
    static final int MAX_ALTERNATING_ROUNDS = 5;

    /**
     * How many consecutive rounds cycling through three signatures stop the tool loop.
     */
    static final int MAX_TRIPLET_ROUNDS = 7;

    private final List<String> recentSignatures = new ArrayList<>();

    /**
     * Records the next tool round and reports whether the loop stalled.
     *
     * @param toolRequests the tool calls of the round, in the order the model made them
     * @return a description of the repetition when the loop stalled, otherwise empty
     */
    Optional<String> record(List<ToolExecutionRequest> toolRequests) {
        recentSignatures.add(signature(toolRequests));

        if (recentSignatures.size() > MAX_TRIPLET_ROUNDS) {
            recentSignatures.removeFirst();
        }

        if (tailRepeatsWithPeriod(1, MAX_IDENTICAL_ROUNDS)) {
            return Optional.of("the identical tool call(s) for " + MAX_IDENTICAL_ROUNDS + " consecutive rounds");
        }

        if (tailRepeatsWithPeriod(2, MAX_ALTERNATING_ROUNDS)) {
            return Optional.of("an alternating pair of tool calls for " + MAX_ALTERNATING_ROUNDS + " consecutive rounds");
        }

        if (tailRepeatsWithPeriod(3, MAX_TRIPLET_ROUNDS)) {
            return Optional.of("a triplet of tool calls for " + MAX_TRIPLET_ROUNDS + " consecutive rounds");
        }

        return Optional.empty();
    }

    /**
     * Whether the last {@code length} rounds repeat with the given period: period 1 means every
     * round equals the one before it, period 2 means every round equals the one two before it,
     * and period 3 means every round equals the one three before it.
     */
    private boolean tailRepeatsWithPeriod(int period, int length) {
        int size = recentSignatures.size();

        if (size < length) {
            return false;
        }

        for (int i = size - length + period; i < size; i++) {
            if (!recentSignatures.get(i).equals(recentSignatures.get(i - period))) {
                return false;
            }
        }

        return true;
    }

    /**
     * The tool calls of a round with their arguments. The tool call id is not part of it,
     * because the server issues a new id for every call, even an identical one.
     */
    private static String signature(List<ToolExecutionRequest> toolRequests) {
        return toolRequests.stream()
                .map(request -> request.name() + " " + (request.arguments() == null ? "{}" : request.arguments()))
                .collect(Collectors.joining(" | "));
    }
}
