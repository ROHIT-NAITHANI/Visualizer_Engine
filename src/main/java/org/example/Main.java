package org.example;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.dtos.ExecutionRequestDto;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        ObjectMapper mapper = new ObjectMapper();

        try {
            ExecutionRequestDto request = readRequest(mapper);
            Path workspace = new SourceFileService().saveSource(request.code());
            new HarnessGenerator().generate(request, workspace);

            List<CompilerService.CompileError> compilationErrors =
                    new CompilerService().compile(workspace);
            if (!compilationErrors.isEmpty()) {
                throw new CompilationFailedException(compilationErrors);
            }

            Tracer.TraceResult result =
                    new Tracer().trace(workspace, request.methodName());
            System.out.println(mapper.writeValueAsString(result));
        } catch (CompilationFailedException e) {
            writeError(mapper, "Compilation failed", Map.of("compileErrors", e.getErrors()));
        } catch (Exception e) {
            writeError(mapper, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private static ExecutionRequestDto readRequest(ObjectMapper mapper) throws Exception {
        ExecutionRequestDto request = mapper.readValue(System.in, ExecutionRequestDto.class);
        if (request == null || request.code() == null || request.methodName() == null) {
            throw new IllegalArgumentException("Request must include code and methodName.");
        }
        
        return request;
    }

    private static void writeError(ObjectMapper mapper, String message) {
        writeError(mapper, message, null);
    }

    private static void writeError(ObjectMapper mapper, String message, Object details) {
        try {
            Map<String, Object> response = new java.util.LinkedHashMap<>();
            response.put("error", message);
            if (details instanceof Map<?, ?> detailMap) {
                detailMap.forEach((key, value) -> response.put(String.valueOf(key), value));
            }
            System.out.println(mapper.writeValueAsString(response));
        } catch (Exception serializationException) {
            System.out.println("{\"error\":\"Failed to serialize execution error\"}");
        }
    }

    public static class CompilationFailedException extends Exception {
        private final java.util.List<CompilerService.CompileError> errors;

        public CompilationFailedException(java.util.List<CompilerService.CompileError> errors) {
            super("Compilation failed");
            this.errors = java.util.List.copyOf(errors);
        }

        public java.util.List<CompilerService.CompileError> getErrors() {
            return errors;
        }
    }
}