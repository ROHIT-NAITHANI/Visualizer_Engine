package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompilerServiceTest {

    private final CompilerService compilerService = new CompilerService();

    @TempDir
    Path workspace;

    @Test
    void shouldReturnNoErrorsWhenCodeCompiles() throws Exception {
        Files.writeString(workspace.resolve("Solution.java"), """
                public class Solution {
                    public int add(int a, int b) {
                        return a + b;
                    }
                }
                """);
        Files.writeString(workspace.resolve("Main.java"), """
                public class Main {
                    public static void main(String[] args) {
                        Solution solution = new Solution();
                        System.out.println(solution.add(1, 2));
                    }
                }
                """);

        List<CompilerService.CompileError> errors =
                compilerService.compile(workspace);

        assertTrue(errors.isEmpty());
        assertTrue(Files.exists(workspace.resolve("Solution.class")));
        assertTrue(Files.exists(workspace.resolve("Main.class")));
    }

    @Test
    void shouldReturnCompileErrorWithLineAndMessage() throws Exception {
        Files.writeString(workspace.resolve("Solution.java"), """
                public class Solution {
                    public int broken() {
                        return
                    }
                }
                """);
        Files.writeString(workspace.resolve("Main.java"), """
                public class Main {}
                """);

        List<CompilerService.CompileError> errors =
                compilerService.compile(workspace);

        assertFalse(errors.isEmpty());
        assertTrue(errors.stream().anyMatch(error ->
                error.line() == 4 && error.message().contains("illegal start")),
                () -> "Unexpected compile errors: " + errors);
    }

    @Test
    void shouldReportMissingSourceFile() throws Exception {
        Files.writeString(workspace.resolve("Main.java"), """
                public class Main {}
                """);

        List<CompilerService.CompileError> errors =
                compilerService.compile(workspace);

        assertFalse(errors.isEmpty());
    }
}
