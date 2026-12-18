package com.framstag.llmaj.lc4j;

import dev.langchain4j.agent.tool.ToolSpecification;

import java.util.List;
import java.util.Optional;

/**
 * Selects the tool specifications a task may see.
 * <p>
 * The whitelist selects, the blacklist then removes. An absent whitelist selects every tool;
 * a present but empty whitelist selects none, which gives a task no tools at all.
 */
public class ToolFilter {
    private final Optional<List<String>> whitelist;
    private final List<String> blacklist;

    public ToolFilter(Optional<List<String>> whitelist,
                      List<String> blacklist) {
        this.whitelist = whitelist;
        this.blacklist = blacklist;
    }

    /**
     * @return a filter that lets every tool through
     */
    public static ToolFilter unrestricted() {
        return new ToolFilter(Optional.empty(), List.of());
    }

    List<ToolSpecification> filter(List<ToolSpecification> specifications) {
        return specifications.stream()
                .filter(specification -> whitelist.map(patterns -> matchesAny(patterns, specification.name()))
                        .orElse(true))
                .filter(specification -> !matchesAny(blacklist, specification.name()))
                .toList();
    }

    private static boolean matchesAny(List<String> patterns, String name) {
        return patterns.stream().anyMatch(name::matches);
    }
}
