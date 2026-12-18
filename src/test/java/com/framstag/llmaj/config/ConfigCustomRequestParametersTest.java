package com.framstag.llmaj.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Server-specific request parameters: empty by default, and loaded from the config file as the
 * nested JSON object they are sent as.
 */
public class ConfigCustomRequestParametersTest {

    @TempDir
    Path tempDir;

    @Test
    void configWithoutTheKeySendsNoCustomParameters() {
        assertTrue(new Config().getCustomRequestParameters().isEmpty());
    }

    @Test
    void nestedParametersAreLoaded() throws IOException {
        Path configFile = tempDir.resolve("config.json");
        Files.writeString(configFile, """
                {
                  "modelProvider": "openai",
                  "modelURL": "http://localhost:8001",
                  "modelName": "test-model",
                  "projectDirectory": "/tmp/project",
                  "analysisDirectory": "analysis/software-architecture",
                  "customRequestParameters": {"chat_template_kwargs": {"enable_thinking": false}}
                }
                """);

        Config config = ConfigLoader.loadFromPath(configFile);

        assertEquals(Map.of("chat_template_kwargs", Map.of("enable_thinking", false)),
                config.getCustomRequestParameters());
    }
}
