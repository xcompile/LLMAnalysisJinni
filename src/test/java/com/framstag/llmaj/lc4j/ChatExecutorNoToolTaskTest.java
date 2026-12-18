package com.framstag.llmaj.lc4j;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.framstag.llmaj.config.Config;
import com.framstag.llmaj.config.ModelProvider;
import com.framstag.llmaj.json.ObjectMapperFactory;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.request.ResponseFormatType;
import dev.langchain4j.model.chat.request.ToolChoice;
import dev.langchain4j.model.chat.request.json.JsonSchema;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.service.tool.ToolArgumentsErrorHandler;
import dev.langchain4j.service.tool.ToolExecutionErrorHandler;
import dev.langchain4j.service.tool.ToolService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A task whose tool filter leaves no tools gets no tools at all: although the tool service
 * registers tools, the requests carry neither tools nor tool_choice, a tool call the model makes
 * anyway is not executed, and the model must answer from its prompt alone.
 */
public class ChatExecutorNoToolTaskTest {

    private static final ObjectMapper mapper = ObjectMapperFactory.getJSONObjectMapperInstance();

    private static final JsonNode SCHEMA = schema("""
            {"type":"object","properties":{"answer":{"type":"string"}},"required":["answer"]}
            """);

    private static final String RAW_SCHEMA = SCHEMA.toString();

    private static final String TOOL_NAME = "countPerWildcard";

    @TempDir
    Path workspace;

    public static class WildcardTool {
        private int executions;

        @Tool("Counts the files per wildcard")
        public String countPerWildcard(@P("The relative path to scan") String path,
                                       @P("An array of filename wildcards") List<String> wildcards) {
            executions++;

            return "counted " + wildcards.size();
        }

        int executions() {
            return executions;
        }
    }

    private static final class ScriptedModel implements ChatModel {
        private final List<AiMessage> script;
        private final List<ChatRequest> requests = new ArrayList<>();

        ScriptedModel(AiMessage... script) {
            this.script = List.of(script);
        }

        @Override
        public ChatResponse chat(ChatRequest chatRequest) {
            requests.add(chatRequest);

            return ChatResponse.builder()
                    .aiMessage(script.get(Math.min(requests.size() - 1, script.size() - 1)))
                    .tokenUsage(new TokenUsage(10, 5, 15))
                    .build();
        }

        List<ChatRequest> requests() {
            return requests;
        }
    }

    private static JsonNode schema(String json) {
        try {
            return mapper.readTree(json);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static AiMessage toolCall(String wildcard) {
        return AiMessage.from(ToolExecutionRequest.builder()
                .id("1")
                .name(TOOL_NAME)
                .arguments("{\"path\":\"\",\"wildcards\":[\"" + wildcard + "\"]}")
                .build());
    }

    private static AiMessage answer(String json) {
        return AiMessage.from(json);
    }

    private ToolService toolService(WildcardTool tool, int maxToolRoundTrips) {
        ToolService toolService = new ToolService();
        toolService.tools(List.of(tool));
        toolService.argumentsErrorHandler(ToolArgumentsErrorHandler.sendExceptionMessageToLlm());
        toolService.executionErrorHandler(ToolExecutionErrorHandler.sendExceptionMessageToLlm());
        toolService.maxToolCallingRoundTrips(maxToolRoundTrips);

        return toolService;
    }

    private Config config(ModelProvider provider, boolean nativeJSON) {
        Config config = new Config();
        config.setModelName("test-model");
        config.setModelProvider(provider);
        config.setNativeJSON(nativeJSON);

        return config;
    }

    /**
     * A whitelist that matches no registered tool, so the filter leaves no tools.
     */
    private TaskStepOutcome run(Config config, ToolService toolService, ChatModel model) throws IOException {
        return run(config, toolService, model, new ToolFilter(Optional.of(List.of("noSuchTool")), List.of()));
    }

    private TaskStepOutcome run(Config config, ToolService toolService, ChatModel model, ToolFilter toolFilter)
            throws IOException {
        ChatExecutionContext executionContext = new ChatExecutionContext(config, model, toolService,
                toolFilter, mapper, "TestTask", null, workspace);

        List<ChatMessage> messages = new LinkedList<>();
        messages.add(UserMessage.from("Answer the question"));

        return new ChatExecutor().executeMessages(config, executionContext, messages, RAW_SCHEMA, SCHEMA);
    }

    @Test
    void anOpenAiTaskWithoutToolsSendsNoToolsAndNoToolChoice() throws IOException {
        WildcardTool tool = new WildcardTool();
        ScriptedModel model = new ScriptedModel(answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(ModelProvider.OPENAI, true), toolService(tool, 10), model);

        assertTrue(outcome.isAccepted(), "the model's answer must be used as is, got: " + outcome.failure());
        assertEquals("ok", outcome.payload().path("answer").asText());
        assertEquals(0, tool.executions(), "a tool-less task must never run a tool");

        assertEquals(2, model.requests().size(), "initial answer plus the final schema request");

        ChatRequestParameters initial = model.requests().get(0).parameters();
        assertNull(initial.toolChoice(), "no tools means no tool_choice, or a 400 from the server");
        assertTrue(initial.toolSpecifications() == null || initial.toolSpecifications().isEmpty(),
                "the registered tool must not be sent to a tool-less task");
        // The OpenAI initial request answers in text; the schema rides on the final request.
        assertEquals(ResponseFormatType.TEXT, initial.responseFormat().type());

        ChatRequestParameters finalRequest = model.requests().get(1).parameters();
        assertNull(finalRequest.toolChoice());
        assertTrue(finalRequest.toolSpecifications() == null || finalRequest.toolSpecifications().isEmpty());
        // With nativeJSON the final request is the one that carries the schema.
        assertInstanceOf(JsonSchema.class, finalRequest.responseFormat().jsonSchema());
    }

    @Test
    void anOllamaTaskWithoutToolsAnswersInOneRequest() throws IOException {
        WildcardTool tool = new WildcardTool();
        ScriptedModel model = new ScriptedModel(answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(ModelProvider.OLLAMA, true), toolService(tool, 10), model);

        assertTrue(outcome.isAccepted(), "the model's answer must be used as is, got: " + outcome.failure());
        assertEquals("ok", outcome.payload().path("answer").asText());
        assertEquals(0, tool.executions());

        assertEquals(1, model.requests().size(), "Ollama needs no separate final request");

        ChatRequestParameters initial = model.requests().get(0).parameters();
        assertNull(initial.toolChoice());
        assertTrue(initial.toolSpecifications() == null || initial.toolSpecifications().isEmpty());
        // Without tools the JSON schema may already ride on the initial request.
        assertInstanceOf(JsonSchema.class, initial.responseFormat().jsonSchema());
    }

    @Test
    void aToolCallForAnUnofferedToolIsNotExecuted() throws IOException {
        WildcardTool tool = new WildcardTool();

        // The tool is registered, but the task is not offered it, so the call is answered like
        // one for an unknown tool.
        ScriptedModel model = new ScriptedModel(toolCall("a"), answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(ModelProvider.OPENAI, false), toolService(tool, 10), model);

        assertEquals(0, tool.executions(), "no tool of a tool-less task may run");
        assertTrue(outcome.isAccepted(), "got: " + outcome.failure());
        assertEquals(3, model.requests().size(), "initial plus the answered round plus the final answer");
    }

    @Test
    void aTaskWithToolsStillSendsToolsAndToolChoice() throws IOException {
        WildcardTool tool = new WildcardTool();
        ScriptedModel model = new ScriptedModel(answer("{\"answer\":\"ok\"}"));

        run(config(ModelProvider.OPENAI, false), toolService(tool, 10), model, ToolFilter.unrestricted());

        ChatRequestParameters initial = model.requests().get(0).parameters();
        assertEquals(ToolChoice.AUTO, initial.toolChoice());
        assertEquals(List.of(TOOL_NAME), initial.toolSpecifications().stream().map(ToolSpecification::name).toList());
    }
}
