package com.framstag.llmaj.lc4j;

import dev.langchain4j.agent.tool.ToolSpecification;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which tool specifications a task may see: an undeclared whitelist leaves every tool in
 * place, an explicitly declared empty whitelist removes every tool, and non-empty
 * whitelist/blacklist lists select and remove by name pattern.
 */
public class ToolFilterTest {

    private static ToolSpecification spec(String name) {
        return ToolSpecification.builder().name(name).build();
    }

    private static List<ToolSpecification> allTools() {
        return List.of(spec("alpha"), spec("beta"), spec("gamma"));
    }

    private static List<String> names(List<ToolSpecification> specifications) {
        return specifications.stream().map(ToolSpecification::name).toList();
    }

    @Test
    void noDeclaredWhitelistLeavesEveryTool() {
        List<ToolSpecification> filtered = new ToolFilter(Optional.empty(), List.of()).filter(allTools());

        assertEquals(List.of("alpha", "beta", "gamma"), names(filtered));
    }

    @Test
    void anExplicitlyEmptyWhitelistExcludesEveryTool() {
        List<ToolSpecification> filtered = new ToolFilter(Optional.of(List.of()), List.of()).filter(allTools());

        assertTrue(filtered.isEmpty(), "toolWhitelist: [] must mean no tools, got " + names(filtered));
    }

    @Test
    void anExplicitlyEmptyWhitelistExcludesEveryToolEvenWithABlacklist() {
        List<ToolSpecification> filtered = new ToolFilter(Optional.of(List.of()), List.of(".*")).filter(allTools());

        assertTrue(filtered.isEmpty());
    }

    @Test
    void aWhitelistSelectsByPattern() {
        List<ToolSpecification> filtered = new ToolFilter(Optional.of(List.of("a.*")), List.of()).filter(allTools());

        assertEquals(List.of("alpha"), names(filtered));
    }

    @Test
    void aBlacklistRemovesByPattern() {
        List<ToolSpecification> filtered = new ToolFilter(Optional.empty(), List.of("b.*")).filter(allTools());

        assertEquals(List.of("alpha", "gamma"), names(filtered));
    }

    @Test
    void theWhitelistSelectsAndTheBlacklistRemoves() {
        // The whitelist selects a.* and b.*, the blacklist then removes b.* again.
        List<ToolSpecification> filtered =
                new ToolFilter(Optional.of(List.of("a.*", "b.*")), List.of("b.*")).filter(allTools());

        assertEquals(List.of("alpha"), names(filtered));
    }

    @Test
    void aToolThatMatchesNeitherListIsNotAdded() {
        // A whitelist that selects nothing must not fall back to the blacklist branch and
        // add every tool it does not name.
        List<ToolSpecification> filtered = new ToolFilter(Optional.of(List.of("x.*")), List.of("y.*")).filter(allTools());

        assertTrue(filtered.isEmpty(), "got " + names(filtered));
    }

    @Test
    void aSelectedToolIsAddedOnlyOnce() {
        List<ToolSpecification> filtered =
                new ToolFilter(Optional.of(List.of("a.*", "b.*")), List.of("z.*")).filter(allTools());

        assertEquals(List.of("alpha", "beta"), names(filtered), "a tool must appear once, not once per matching list");
    }
}
