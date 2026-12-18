## ADDED Requirements

### Requirement: A repeating tool loop is stopped

The engine SHALL stop the tool loop of an attempt when the model requests the identical tool calls for 3 consecutive rounds, or alternates between two identical sets of tool calls for 5 consecutive rounds. Tool calls are identical when their tool names and arguments are equal; the call id SHALL NOT be considered. The round that completes the repetition SHALL NOT be executed, and the engine SHALL send a final request without tools that asks for the response in the task's response format.

#### Scenario: Identical rounds

- **WHEN** the model requests the identical tool calls for 3 consecutive rounds
- **THEN** the third round SHALL NOT be executed
- **AND** the next model request SHALL carry no tools and no tool choice

#### Scenario: Alternating rounds

- **WHEN** the model alternates between two sets of tool calls for 5 consecutive rounds
- **THEN** the fifth round SHALL NOT be executed
- **AND** the next model request SHALL carry no tools and no tool choice

#### Scenario: Progress resets the count

- **WHEN** a round differs from the repeating pattern
- **THEN** the repetition count SHALL restart with that round

#### Scenario: Repetition is recognised before the round bound

- **WHEN** the repetition is complete before the tool round bound is reached
- **THEN** the attempt SHALL continue with the final request instead of being rejected for exceeding the bound
