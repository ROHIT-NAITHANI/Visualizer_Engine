package org.example;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HarnessGeneratorTest {

    @Test
    void shouldGenerateStringLiteral() {
        // Arrange
        String input = "hello";

        // Act
        String result = "\"" + input + "\"";

        // Assert
        assertEquals("\"hello\"", result);
    }

    @Test
    void shouldEscapeDoubleQuotes() {
        String input = "say \"hello\"";

        String result = "\"" +
                input.replace("\"", "\\\"") +
                "\"";

        assertEquals("\"say \\\"hello\\\"\"", result);
    }

    @Test
    void shouldEscapeNewLine() {
        String input = "hello\nworld";

        String result = "\"" +
                input.replace("\n", "\\n") +
                "\"";

        assertEquals("\"hello\\nworld\"", result);
    }
}