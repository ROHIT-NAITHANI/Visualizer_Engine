package org.example;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class SourceFileService {

    public Path saveSource(String code) throws IOException {
        Path workspace = Files.createTempDirectory("nopecode-"); // already unique

        Files.writeString(workspace.resolve("Solution.java"),
                "import java.util.*; " + code); // same line, so line numbers don't shift

        return workspace;
    }
}