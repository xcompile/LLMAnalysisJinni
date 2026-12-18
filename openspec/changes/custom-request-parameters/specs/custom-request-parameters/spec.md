## ADDED Requirements

### Requirement: Custom request parameters are sent to OpenAI-compatible endpoints

The engine SHALL send every entry of the `customRequestParameters` object in `config.json` as an additional top-level parameter of each request to the OpenAI provider, with its nested structure preserved, in the streaming and in the non-streaming mode. When the setting is absent, the engine SHALL send no additional parameters.

#### Scenario: Parameters configured

- **WHEN** `config.json` contains `"customRequestParameters": {"chat_template_kwargs": {"enable_thinking": false}}`
- **AND** the model provider is the OpenAI provider
- **THEN** every model request SHALL carry `chat_template_kwargs` with the value `{"enable_thinking": false}`

#### Scenario: Setting absent

- **WHEN** `config.json` contains no `customRequestParameters` entry
- **THEN** model requests SHALL carry no additional parameters
