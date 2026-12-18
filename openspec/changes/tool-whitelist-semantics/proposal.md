## Why

The tool whitelist and blacklist of a task do not select the tools the way their names suggest:

- An empty `toolWhitelist` is treated like an absent one, so `toolWhitelist: []` sends the **full** tool list (all built-ins plus MCP tools, roughly 10k prompt tokens per request). There is no way to give a task no tools.
- When both lists are set, a tool matching the whitelist is added twice, and a tool matching neither list is added through the blacklist branch.

## What Changes

- `TaskDefinition` distinguishes an absent `toolWhitelist` from a declared one (`Optional<List<String>>`).
- `ToolFilter` applies one rule: the whitelist selects (absent selects every tool, empty selects none), the blacklist then removes. Every tool appears at most once.
- `ToolFilter.unrestricted()` replaces the "two empty lists" idiom.

## Capabilities

### Modified Capabilities
- `llm-tool-execution`: adds the selection rule for the tools a task is offered.

## Impact

- `ToolFilter`, `TaskDefinition`, the two `ToolFilter` construction sites in `AnalyseCmd` (unchanged source, new type).
- Task files that declare `toolWhitelist: []` now get no tools instead of all tools. Task files that declare no whitelist are unaffected.
