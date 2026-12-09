package org.example;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SourceFileServiceTest {

    private final SourceFileService sourceFileService = new SourceFileService();

    @Test
    void shouldCreateWorkspaceAndSaveSolutionSource() throws Exception {
        Path workspace = sourceFileService.saveSource("""
                public class Solution {
                    public int add(int a, int b) {
                        return a + b;
                    }
                }
                """);

        try {
            Path sourceFile = workspace.resolve("Solution.java");

            assertTrue(Files.isDirectory(workspace));
            assertTrue(Files.isRegularFile(sourceFile));
            assertEquals(
                    "import java.util.*; " +
                            """
                            public class Solution {
                                public int add(int a, int b) {
                                    return a + b;
                                }
                            }
                            """,
                    Files.readString(sourceFile)
            );
        } finally {
            Files.deleteIfExists(workspace.resolve("Solution.java"));
            Files.deleteIfExists(workspace);
        }
    }

    @Test
    void shouldRejectNullCode() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> sourceFileService.saveSource(null)
        );

        assertEquals("Submitted code must not be blank.", exception.getMessage());
    }

    @Test
    void shouldRejectBlankCode() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> sourceFileService.saveSource("   \n\t")
        );

        assertEquals("Submitted code must not be blank.", exception.getMessage());
    }
}
