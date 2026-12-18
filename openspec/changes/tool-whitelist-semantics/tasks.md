## 1. Selection rule

- [x] 1.1 `TaskDefinition.getToolWhitelist()` returns `Optional<List<String>>`: empty when the task declares no whitelist, present (possibly empty) otherwise. Verify: `TaskDefinitionTest` loads a task with `toolWhitelist: []` and one without.
- [x] 1.2 Rewrite `ToolFilter.filter` as "whitelist selects, blacklist removes", add `ToolFilter.unrestricted()`, and use it in the tests that passed two empty lists. Verify: `ToolFilterTest` covers absent, empty, selecting, removing, combined, neither-matching and duplicate cases.

## 2. Verification

- [x] 2.1 `mvn -B verify` and `openspec validate --all --strict` are green.
