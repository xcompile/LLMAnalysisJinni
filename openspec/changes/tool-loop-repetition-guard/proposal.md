## Why

Some models stop making progress in the tool loop: they re-request the same tool call(s) round after round, or oscillate between two calls (A B A B ...), although every result is already in the conversation. Such an attempt burns the whole tool round bound and is rejected, and the next attempt usually does the same.

## What Changes

- A new `ToolRoundRepetitionGuard` records the signature (tool names and arguments, without call ids) of every tool round and reports a stall after 3 identical consecutive rounds or 5 consecutive rounds alternating between two signatures.
- On a stall, `ChatExecutor` does not execute the repeated round, does not add it to the chat memory, logs a warning, and sends the final answer request (no tools, response schema), so the model answers from the results it already has.
- The final answer request is also sent for Ollama when the last response still asks for tools.

## Capabilities

### Modified Capabilities
- `llm-tool-execution`: a repeating tool loop is stopped and the final answer is requested.

## Impact

- New `ToolRoundRepetitionGuard`; a few lines in the tool loop of `ChatExecutor`.
- Attempts that previously failed on the tool round bound by repetition now end with an answer.
