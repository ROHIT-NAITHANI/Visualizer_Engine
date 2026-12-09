package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TracerTest {

    @TempDir
    Path workspace;

    private final CompilerService compilerService = new CompilerService();
    private final Tracer tracer = new Tracer();

    @Test
    void shouldCapturePrimitiveParametersAndReturnValue() throws Exception {
        writeSourceFiles("""
                public class Solution {
                    public boolean inspect(byte small, short medium, char letter, float ratio) {
                        boolean matches = small == 7 && medium == 12
                                && letter == 'A' && ratio == 1.5f;
                        return matches;
                    }
                }
                """, """
                public class Main {
                    public static void main(String[] args) {
                        new Solution().inspect((byte) 7, (short) 12, 'A', 1.5f);
                    }
                }
                """);

        Tracer.TraceResult result = compileAndTrace("inspect");

        assertEquals(true, result.output());
        assertFalse(result.steps().isEmpty());

        Map<String, Object> locals = localsFromFirstLine(result.steps());
        assertEquals(7L, locals.get("small"));
        assertEquals(12L, locals.get("medium"));
        assertEquals("A", locals.get("letter"));
        assertEquals(1.5d, locals.get("ratio"));
    }

    @Test
    void shouldReturnArrayValuesAsAList() throws Exception {
        writeSourceFiles("""
                public class Solution {
                    public int[] values() {
                        return new int[]{4, 5, 6};
                    }
                }
                """, """
                public class Main {
                    public static void main(String[] args) {
                        new Solution().values();
                    }
                }
                """);

        Tracer.TraceResult result = compileAndTrace("values");

        assertEquals(List.of(4L, 5L, 6L), result.output());
        assertTrue(result.steps().stream().anyMatch(step ->
                "return".equals(step.get("event"))
                        && List.of(4L, 5L, 6L).equals(step.get("returnValue"))));
    }

    private void writeSourceFiles(String solution, String main) throws Exception {
        Files.writeString(workspace.resolve("Solution.java"), solution);
        Files.writeString(workspace.resolve("Main.java"), main);
    }

    private Tracer.TraceResult compileAndTrace(String methodName) throws Exception {
        List<CompilerService.CompileError> errors = compilerService.compile(workspace);
        assertTrue(errors.isEmpty(), () -> "Compilation errors: " + errors);
        return tracer.trace(workspace, methodName);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> localsFromFirstLine(List<Map<String, Object>> steps) {
        return (Map<String, Object>) steps.stream()
                .filter(step -> "line".equals(step.get("event")))
                .findFirst()
                .orElseThrow()
                .get("locals");
    }
}
