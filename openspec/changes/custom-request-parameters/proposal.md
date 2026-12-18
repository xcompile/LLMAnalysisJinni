## Why

Some OpenAI-compatible servers accept options the OpenAI client does not model. A Qwen3 model behind vLLM, for example, thinks by default; it only stops when every request carries `chat_template_kwargs: {"enable_thinking": false}`. Thinking during tool-loop calls costs time and tokens, and the client flags `sendThinking`/`returnThinking` do not switch it off on the server.

## What Changes

- New optional `customRequestParameters` setting in `config.json`: a JSON object whose entries are sent as additional top-level parameters with every request of the OpenAI provider, in the synchronous and in the streaming client.
- Built-in default: empty, so nothing changes for workspaces that do not set it (real OpenAI endpoints reject unknown parameters).
- The effective value is logged with the other settings at run start.

Example:

```json
"customRequestParameters": {"chat_template_kwargs": {"enable_thinking": false}}
```

## Capabilities

### New Capabilities
- `custom-request-parameters`: server-specific request parameters for the OpenAI provider.

## Impact

- `Config` (new setting), `ChatModelFactory` (both OpenAI builders pass the map through).
- Ollama and LocalAI are unaffected.
