
package org.example;

import javax.tools.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class CompilerService {
    public record CompileError(int line, String message) {}

    public List<CompileError> compile(Path workspace) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("A JDK is required to compile submitted code.");
        }

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fileManager =
                     compiler.getStandardFileManager(diagnostics, null, null)) {
            Iterable<? extends JavaFileObject> sourceFiles = fileManager.getJavaFileObjects(
                    workspace.resolve("Solution.java"),
                    workspace.resolve("Main.java"));

            boolean compiled = compiler.getTask(
                    null,
                    fileManager,
                    diagnostics,
                    List.of("-g", "-d", workspace.toString()),
                    null,
                    sourceFiles
            ).call();

            return compiled ? List.of() : collectCompileErrors(diagnostics);
        }
    }

    private List<CompileError> collectCompileErrors(
            DiagnosticCollector<JavaFileObject> diagnostics
    ) {
        List<CompileError> errors = new ArrayList<>();
        for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
            if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                errors.add(new CompileError(
                        (int) diagnostic.getLineNumber(),
                        diagnostic.getMessage(null)
                ));
            }
        }
        return errors;
    }
}
