package org.example;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class SourceFileService {
    private static final String JAVA_UTIL_IMPORT = "import java.util.*; ";
    private static final String SOURCE_FILE_NAME = "Solution.java";

    public Path saveSource(String code) throws IOException {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Submitted code must not be blank.");
        }
        Path workspace = Files.createTempDirectory("visuliser-engine-");
        Files.writeString(
                workspace.resolve(SOURCE_FILE_NAME),
                JAVA_UTIL_IMPORT + code
        );
        return workspace;
    }
}