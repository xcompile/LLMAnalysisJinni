## 1. Setting

- [x] 1.1 Add `customRequestParameters` (`Map<String, Object>`, default empty) to `Config`, include it in `toString` and in the effective-settings log. Verify: `ConfigCustomRequestParametersTest`.

## 2. Clients

- [x] 2.1 Pass the map to `customParameters` of the synchronous and the streaming OpenAI builder in `ChatModelFactory`. Verify: `ChatModelFactoryTest.customRequestParametersAreSentByBothOpenAiClients`.

## 3. Verification

- [x] 3.1 `mvn -B verify` and `openspec validate --all --strict` are green.
