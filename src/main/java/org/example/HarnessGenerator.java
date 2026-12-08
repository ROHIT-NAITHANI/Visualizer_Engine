package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import org.example.dtos.ExecutionRequestDto;
import org.example.dtos.ParamDto;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class HarnessGenerator {

    public Path generate(ExecutionRequestDto request, Path workspace) throws IOException {
        String declarations = buildDeclarations(request);
        String argumentNames = buildArgumentNames(request);
        String harness = """
                public class Main {
                    public static void main(String[] args) throws Exception {
                %s        new Solution().%s(%s);
                    }
                }
                """.formatted(declarations, request.methodName(), argumentNames);
        Path mainFile = workspace.resolve("Main.java");
        Files.writeString(mainFile, harness);
        return mainFile;
    }

    private String buildDeclarations(ExecutionRequestDto request) {
        if (request.params() == null) {
            return "";
        }

        StringBuilder declarations = new StringBuilder();
        for (ParamDto parameter : request.params()) {
            JsonNode value = request.input() == null ? null : request.input().get(parameter.name());
            if (value == null || value.isNull()) {
                throw new IllegalArgumentException(
                        "Missing input value for parameter: " + parameter.name()
                );
            }
            declarations
                    .append("        ")
                    .append(parameter.type())
                    .append(" ")
                    .append(parameter.name())
                    .append(" = ")
                    .append(literal(parameter.type(), value))
                    .append(";\n");
        }
        return declarations.toString();
    }

    private String buildArgumentNames(ExecutionRequestDto request) {
        if (request.params() == null) {
            return "";
        }
        return request.params().stream()
                .map(ParamDto::name)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private String literal(String type, JsonNode v) {
        return switch (type) {
            case "String" -> "\"" + escapeJavaString(v.asText()) + "\"";
            case "int" -> String.valueOf(v.asInt());
            case "int[]" -> {
                List<String> items = new ArrayList<>();
                v.forEach(n -> items.add(String.valueOf(n.asInt())));
                yield "new int[]{" + String.join(", ", items) + "}";
            }
            default -> throw new IllegalArgumentException("Unsupported type: " + type);
        };
    }


    private String escapeJavaString(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}