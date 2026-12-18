## 1. Guard

- [x] 1.1 Add `ToolRoundRepetitionGuard` (round signature without call ids, identical and alternating detection). Verify: `ToolRoundRepetitionGuardTest`.

## 2. Tool loop

- [x] 2.1 In `ChatExecutor`, record every round before it is added to the chat memory; on a stall log a warning and leave the loop; send the final request whenever the last response still asks for tools. Verify: `ChatExecutorToolRepetitionTest`.

## 3. Verification

- [x] 3.1 `mvn -B verify` and `openspec validate --all --strict` are green.
