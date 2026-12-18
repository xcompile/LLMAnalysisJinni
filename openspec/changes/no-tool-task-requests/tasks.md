## 1. Offered tools

- [x] 1.1 `ToolPolicy` carries the filtered tool specifications and the executors of exactly those tools; the tool names in the unknown-tool answer are derived from them. Verify: `ChatExecutorNoToolTaskTest.aToolCallForAnUnofferedToolIsNotExecuted`.

## 2. Request parameters

- [x] 2.1 Build the initial/intermediate request parameters with one builder: sampling settings unless LocalAI, JSON schema for Ollama with native JSON, otherwise text, tool choice and tools only when tools are offered. Remove the pass-through `createIntermediateChatRequestParameters`. Verify: `ChatExecutorNoToolTaskTest` (OpenAI and Ollama without tools, OpenAI with tools) and the existing `ChatExecutor*Test` suites.

## 3. Verification

- [x] 3.1 `mvn -B verify` and `openspec validate --all --strict` are green.
