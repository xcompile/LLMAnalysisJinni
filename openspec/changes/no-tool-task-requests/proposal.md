## Why

`ChatExecutor` always sends `tool_choice: auto` together with the filtered tool list. When the filter leaves no tools (for example a `toolWhitelist` that names a tool that is not registered), the request carries a tool choice without tools, and OpenAI-compatible servers reject it with HTTP 400.

In addition, the filtered tool list only shapes the request: a call for a registered tool that the task is not offered is still executed.

## What Changes

- The offered tools (specifications and executors) are computed once per attempt in the `ToolPolicy`.
- The initial and intermediate request parameters are built in one place; tool choice and tool list are added only when the task is offered at least one tool. The duplicated per-provider builders collapse into one builder with the provider differences as conditions.
- Only the executors of offered tools can run. A call for any other tool is answered like a call for an unknown tool.

## Capabilities

### Modified Capabilities
- `llm-tool-execution`: requests of a task without tools carry no tool choice, and only offered tools are executed.

## Impact

- `ChatExecutor` only. The request shape for tasks with tools is unchanged for all three providers.
