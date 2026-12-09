package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.example.dtos.ExecutionRequestDto;
import org.example.dtos.ParamDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HarnessGeneratorTest {

    private final HarnessGenerator harnessGenerator = new HarnessGenerator();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @TempDir
    Path workspace;

    @Test
    void shouldGenerateHarnessWithIntegerArguments() throws IOException {
        ExecutionRequestDto request = request(
                "add",
                List.of(new ParamDto("a", "int"), new ParamDto("b", "int")),
                objectMapper.createObjectNode().put("a", 2).put("b", 3)
        );

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);

        assertEquals(workspace.resolve("Main.java"), mainFile);
        assertTrue(source.contains("int a = 2;"));
        assertTrue(source.contains("int b = 3;"));
        assertTrue(source.contains("new Solution().add(a, b);"));
    }

    @Test
    void shouldEscapeSpecialCharactersInStringInput() throws IOException {
        String input = "say \"hello\"\nworld\\";
        ExecutionRequestDto request = request(
                "print",
                List.of(new ParamDto("text", "String")),
                objectMapper.createObjectNode().put("text", input)
        );

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);

        assertTrue(source.contains("String text = \"say \\\"hello\\\"\\nworld\\\\\";"));
    }

    @Test
    void shouldGenerateIntArrayLiteral() throws IOException {
        ObjectNode input = objectMapper.createObjectNode();
        input.putArray("numbers").add(1).add(2).add(3);
        ExecutionRequestDto request = request(
                "sum",
                List.of(new ParamDto("numbers", "int[]")),
                input
        );

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);

        assertTrue(source.contains("int[] numbers = new int[]{1, 2, 3};"));
        assertTrue(source.contains("new Solution().sum(numbers);"));
    }

    @Test
    void shouldGenerateAllPrimitiveAndStringArrayInputs() throws Exception {
        ObjectNode input = objectMapper.createObjectNode();
        input.putArray("booleans").add(true).add(false);
        input.putArray("bytes").add((byte) -8).add((byte) 7);
        input.putArray("characters").add("A").add("'");
        input.putArray("shorts").add((short) -1234).add((short) 5);
        input.putArray("integers").add(1).add(-2);
        input.putArray("longs").add(3L).add(-4L);
        input.putArray("floats").add(1.25).add(-2.5);
        input.putArray("doubles").add(3.14).add(-0.5);
        input.putArray("words").add("hello").add("say \"hi\"");

        List<ParamDto> params = List.of(
                new ParamDto("booleans", "boolean[]"),
                new ParamDto("bytes", "byte[]"),
                new ParamDto("characters", "char[]"),
                new ParamDto("shorts", "short[]"),
                new ParamDto("integers", "int[]"),
                new ParamDto("longs", "long[]"),
                new ParamDto("floats", "float[]"),
                new ParamDto("doubles", "double[]"),
                new ParamDto("words", "String[]")
        );
        String solution = """
                public class Solution {
                    public void inspect(boolean[] booleans, byte[] bytes, char[] characters,
                            short[] shorts, int[] integers, long[] longs, float[] floats,
                            double[] doubles, String[] words) {}
                }
                """;
        ExecutionRequestDto request = new ExecutionRequestDto(solution, "inspect", params, input);

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);
        Files.writeString(workspace.resolve("Solution.java"), solution);

        assertTrue(source.contains("boolean[] booleans = new boolean[]{true, false};"));
        assertTrue(source.contains("byte[] bytes = new byte[]{-8, 7};"));
        assertTrue(source.contains("char[] characters = new char[]{'A', '\\''};"));
        assertTrue(source.contains("short[] shorts = new short[]{-1234, 5};"));
        assertTrue(source.contains("int[] integers = new int[]{1, -2};"));
        assertTrue(source.contains("long[] longs = new long[]{3L, -4L};"));
        assertTrue(source.contains("float[] floats = new float[]{1.25F, -2.5F};"));
        assertTrue(source.contains("double[] doubles = new double[]{3.14, -0.5};"));
        assertTrue(source.contains("String[] words = new String[]{\"hello\", \"say \\\"hi\\\"\"};"));

        List<CompilerService.CompileError> errors = new CompilerService().compile(workspace);
        assertTrue(errors.isEmpty(), () -> "Generated array harness did not compile: " + errors);
    }

    @Test
    void shouldGenerateBooleanLongAndDoubleLiterals() throws IOException {
        ExecutionRequestDto request = request(
                "check",
                List.of(
                        new ParamDto("active", "boolean"),
                        new ParamDto("count", "long"),
                        new ParamDto("ratio", "double")
                ),
                objectMapper.createObjectNode()
                        .put("active", true)
                        .put("count", Long.MAX_VALUE)
                        .put("ratio", 3.14)
        );

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);

        assertTrue(source.contains("boolean active = true;"));
        assertTrue(source.contains("long count = 9223372036854775807L;"));
        assertTrue(source.contains("double ratio = 3.14;"));
        assertTrue(source.contains("new Solution().check(active, count, ratio);"));
    }

    @Test
    void shouldGenerateFloatCharShortAndByteLiterals() throws IOException {
        ExecutionRequestDto request = request(
                "check",
                List.of(
                        new ParamDto("ratio", "float"),
                        new ParamDto("initial", "char"),
                        new ParamDto("offset", "short"),
                        new ParamDto("level", "byte")
                ),
                objectMapper.createObjectNode()
                        .put("ratio", 1.25)
                        .put("initial", "R")
                        .put("offset", (short) -1234)
                        .put("level", (byte) -8)
        );

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);

        assertTrue(source.contains("float ratio = 1.25F;"));
        assertTrue(source.contains("char initial = 'R';"));
        assertTrue(source.contains("short offset = -1234;"));
        assertTrue(source.contains("byte level = -8;"));
        assertTrue(source.contains("new Solution().check(ratio, initial, offset, level);"));
    }

    @Test
    void shouldEscapeSingleQuoteInCharLiteral() throws IOException {
        ExecutionRequestDto request = request(
                "print",
                List.of(new ParamDto("quote", "char")),
                objectMapper.createObjectNode().put("quote", "'")
        );

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);

        assertTrue(source.contains("char quote = '\\'';"));
    }

    @Test
    void shouldRejectCharValueWithMoreThanOneCharacter() {
        ExecutionRequestDto request = request(
                "print",
                List.of(new ParamDto("initial", "char")),
                objectMapper.createObjectNode().put("initial", "too long")
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> harnessGenerator.generate(request, workspace)
        );

        assertEquals(
                "char parameter must contain exactly one character.",
                exception.getMessage()
        );
    }

    @Test
    void shouldGenerateCallWithoutArgumentsWhenThereAreNoParameters() throws IOException {
        ExecutionRequestDto request = request(
                "run",
                List.of(),
                objectMapper.createObjectNode()
        );

        Path mainFile = harnessGenerator.generate(request, workspace);
        String source = Files.readString(mainFile);

        assertTrue(source.contains("new Solution().run();"));
    }

    @Test
    void shouldRejectMissingInputValue() {
        ExecutionRequestDto request = request(
                "add",
                List.of(new ParamDto("a", "int")),
                objectMapper.createObjectNode()
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> harnessGenerator.generate(request, workspace)
        );

        assertEquals("Missing input value for parameter: a", exception.getMessage());
    }

    @Test
    void shouldRejectUnsupportedParameterType() {
        ExecutionRequestDto request = request(
                "run",
                List.of(new ParamDto("value", "Date")),
                objectMapper.createObjectNode().put("value", "today")
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> harnessGenerator.generate(request, workspace)
        );

        assertEquals("Unsupported type: Date", exception.getMessage());
    }

    private ExecutionRequestDto request(
            String methodName,
            List<ParamDto> params,
            JsonNode input
    ) {
        return new ExecutionRequestDto("public class Solution {}", methodName, params, input);
    }
}
