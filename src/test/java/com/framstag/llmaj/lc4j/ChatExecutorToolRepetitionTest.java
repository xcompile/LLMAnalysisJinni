package com.framstag.llmaj.lc4j;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.framstag.llmaj.config.Config;
import com.framstag.llmaj.json.ObjectMapperFactory;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A model that re-requests exactly the same tool call(s) has stopped making progress: the
 * answer to the repeated request is already in the conversation. After three consecutive
 * identical rounds the engine stops the tool loop and forces the final answer, instead of
 * burning the whole tool round bound and rejecting the attempt — attempt after attempt,
 * identically.
 */
public class ChatExecutorToolRepetitionTest {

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

    private Config config(int maxToolRoundTrips) {
        Config config = new Config();
        config.setModelName("test-model");
        config.setMaxToolRoundTrips(maxToolRoundTrips);

        return config;
    }

    private TaskStepOutcome run(Config config, ToolService toolService, ChatModel model) throws IOException {
        ChatExecutionContext executionContext = new ChatExecutionContext(config, model, toolService,
                new ToolFilter(List.of(), List.of()), mapper, "TestTask", null, workspace);

        List<ChatMessage> messages = new LinkedList<>();
        messages.add(UserMessage.from("Answer the question"));

        return new ChatExecutor().executeMessages(config, executionContext, messages, RAW_SCHEMA, SCHEMA);
    }

    @Test
    void repeatedIdenticalToolCallsAreStoppedAndTheFinalAnswerIsForced() throws IOException {
        WildcardTool tool = new WildcardTool();
        ScriptedModel model = new ScriptedModel(
                toolCall("a"), toolCall("a"), toolCall("a"),
                answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(40), toolService(tool, 40), model);

        assertTrue(outcome.isAccepted(), "the forced final answer must be used, got: " + outcome.failure());
        assertEquals("ok", outcome.payload().path("answer").asText());
        assertEquals(2, tool.executions(), "the third identical round must not be executed");
        assertEquals(4, model.requests().size(), "initial plus two rounds plus the forced final answer");

        // The final answer request must not carry a dangling tool call without a result.
        ChatMessage lastMessage = model.requests().getLast().messages().getLast();
        assertInstanceOf(ToolExecutionResultMessage.class, lastMessage);

        // And it must no longer offer tools.
        assertNull(model.requests().getLast().parameters().toolChoice());
    }

    @Test
    void theGuardTakesPrecedenceOverTheRoundBound() throws IOException {
        WildcardTool tool = new WildcardTool();

        // Without the guard, this model would be rejected at the bound of two; with it, the
        // third identical round is what triggers the forced final answer.
        ScriptedModel model = new ScriptedModel(
                toolCall("a"), toolCall("a"), toolCall("a"),
                answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(2), toolService(tool, 2), model);

        assertTrue(outcome.isAccepted(), "the guard must fire before the bound rejects, got: " + outcome.failure());
        assertEquals(2, tool.executions());
    }

    @Test
    void anAlternatingPairOfIdenticalCallsIsStoppedAndTheFinalAnswerIsForced() throws IOException {
        WildcardTool tool = new WildcardTool();

        // The model oscillates between two calls (A B A B ...): no single round is identical to
        // the one before it, so only the alternating-pair check recognises the stall. Each
        // result is already in the conversation after the first cycle.
        ScriptedModel model = new ScriptedModel(
                toolCall("a"), toolCall("b"), toolCall("a"), toolCall("b"),
                toolCall("a"),
                answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(40), toolService(tool, 40), model);

        assertTrue(outcome.isAccepted(), "the forced final answer must be used, got: " + outcome.failure());
        assertEquals("ok", outcome.payload().path("answer").asText());
        assertEquals(4, tool.executions(), "the two complete cycles run, the third is not");
        assertEquals(6, model.requests().size(), "initial plus four rounds plus the forced final answer");

        // The final answer request must not carry a dangling tool call without a result.
        ChatMessage lastMessage = model.requests().getLast().messages().getLast();
        assertInstanceOf(ToolExecutionResultMessage.class, lastMessage);
        assertNull(model.requests().getLast().parameters().toolChoice());
    }

    @Test
    void aDifferentToolCallResetsTheRepetitionCount() throws IOException {
        WildcardTool tool = new WildcardTool();
        ScriptedModel model = new ScriptedModel(
                toolCall("a"), toolCall("a"), toolCall("b"),
                answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(40), toolService(tool, 40), model);

        assertTrue(outcome.isAccepted(), "a new call is progress and must not be stopped, got: " + outcome.failure());
        assertEquals(3, tool.executions(), "every different round must run");
        assertEquals(4, model.requests().size());
    }

    @Test
    void repetitionIsOnlyCountedConsecutively() throws IOException {
        WildcardTool tool = new WildcardTool();
        ScriptedModel model = new ScriptedModel(
                toolCall("a"), toolCall("a"), toolCall("b"), toolCall("a"), toolCall("a"),
                answer("{\"answer\":\"ok\"}"));

        TaskStepOutcome outcome = run(config(40), toolService(tool, 40), model);

        assertTrue(outcome.isAccepted(), "two identical rounds in a row are below the guard, got: " + outcome.failure());
        assertEquals(5, tool.executions(), "the intervening different call must reset the count");
        assertEquals(6, model.requests().size());
    }
}
