## ADDED Requirements

### Requirement: A task without tools sends no tool choice

When the tool filter of a task leaves no tools, the engine SHALL send its model requests without a tool list and without a tool choice. When the task is offered at least one tool, the engine SHALL send the offered tools with an automatic tool choice.

#### Scenario: Filter leaves no tools

- **WHEN** the tool filter of a task leaves no registered tool
- **THEN** no model request of the task SHALL carry a tool choice or a tool list

#### Scenario: Filter leaves tools

- **WHEN** the tool filter of a task leaves at least one tool
- **THEN** the initial model request SHALL carry exactly the offered tools and an automatic tool choice

### Requirement: Only offered tools are executed

The engine SHALL execute a requested tool only when the task is offered that tool. A request for a registered tool that the task is not offered SHALL be answered like a request for a tool that does not exist.

#### Scenario: Registered tool not offered

- **WHEN** the model requests a registered tool that the tool filter of the task removed
- **THEN** the tool SHALL NOT be executed
- **AND** the model SHALL receive a tool result that names the tools the task is offered
