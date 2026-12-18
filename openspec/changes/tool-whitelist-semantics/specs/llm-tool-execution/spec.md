## ADDED Requirements

### Requirement: The tool lists of a task select the tools it is offered

The engine SHALL offer a task the tools that its `toolWhitelist` selects and its `toolBlacklist` does not remove. A task that declares no `toolWhitelist` SHALL be offered every registered tool that the blacklist does not remove. A task that declares an empty `toolWhitelist` SHALL be offered no tools. Every tool SHALL be offered at most once.

#### Scenario: No whitelist declared

- **WHEN** a task declares no `toolWhitelist` and no `toolBlacklist`
- **THEN** the task SHALL be offered every registered tool

#### Scenario: Empty whitelist declared

- **WHEN** a task declares `toolWhitelist: []`
- **THEN** the task SHALL be offered no tools, whatever its `toolBlacklist` contains

#### Scenario: Whitelist selects, blacklist removes

- **WHEN** a task declares a `toolWhitelist` and a `toolBlacklist`
- **THEN** the task SHALL be offered exactly the tools that match a whitelist pattern and match no blacklist pattern
- **AND** a tool that matches neither list SHALL NOT be offered
- **AND** a tool that matches several whitelist patterns SHALL be offered once
