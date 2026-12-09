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
//    this is how the requests this looked
//    ExecutionRequestDto[code=public class Solution {
//        public int add(int a, int b) {
//            return a + b;
//        }
//    }, methodName=add, params=[ParamDto[name=a, type=int], ParamDto[name=b, type=int]], input={"a":2,"b":3}]



//    The first %s is replaced by declarations—the code that declares variables from the request’s inputs.
//    The next %s is replaced by request.methodName().
//    The last %s is replaced by argumentNames, the parameter variable names.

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



//    this is to convert the request to variable declarations
    private String buildDeclarations(ExecutionRequestDto request) {
        List<ParamDto> parameters = request.params();
        if (parameters == null) {
            return "";
        }

        StringBuilder declarations = new StringBuilder();
        for (ParamDto parameter : parameters) {
            JsonNode value = requireInputValue(request, parameter);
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

    private JsonNode requireInputValue(ExecutionRequestDto request, ParamDto parameter) {
        JsonNode input = request.input();
        JsonNode value = input == null ? null : input.get(parameter.name()); // if request input is null then value is changed to null
        if (value == null || value.isNull()) {
            throw new IllegalArgumentException(
                    "Missing input value for parameter: " + parameter.name()
            );
        }
        return value;
    }

    private String buildArgumentNames(ExecutionRequestDto request) {
        if (request.params() == null) {
            return "";
        }
        return request.params().stream()
                .map(ParamDto::name)
                .collect(java.util.stream.Collectors.joining(", "));
    }


    // this will return the value of the jsonNode to a string
    private String literal(String type, JsonNode v) {
        return switch (type) {
            case "String" -> "\"" + escapeJavaString(v.asText()) + "\"";
            case "int" -> String.valueOf(v.asInt());
            case "boolean" -> String.valueOf(v.asBoolean());
            case "long" -> v.asLong() + "L";
            case "double" -> String.valueOf(v.asDouble());
            case "float" -> v.floatValue() + "F";
            case "char" -> charLiteral(v.asText());
            case "short", "byte" -> String.valueOf(v.asInt());
            case "boolean[]", "byte[]", "char[]", "short[]", "int[]",
                    "long[]", "float[]", "double[]", "String[]" ->
                    arrayLiteral(type.substring(0, type.length() - 2), v);
            {
                "code": "public class Solution {\n    public double averageTemperature(float[] temperatures) {\n        double total = 0;\n        for (float temperature : temperatures) {\n            total += temperature;\n        }\n        return total / temperatures.length;\n    }\n}",
                    "methodName": "averageTemperature",
                    "params": [
                { "name": "temperatures", "type": "float[]" }
  ],
                "input": {
                "temperatures": [20.0, 22.0, 24.0, 24.0]
            }
            } default -> throw new IllegalArgumentException("Unsupported type: " + type);
        };
    }

    private String arrayLiteral(String elementType, JsonNode value) {
        if (!value.isArray()) {
            throw new IllegalArgumentException("Expected an array for type: " + elementType + "[]");
        }

        List<String> items = new ArrayList<>();
        value.forEach(item -> items.add(literal(elementType, item)));
        return "new " + elementType + "[]{" + String.join(", ", items) + "}";
    }

    private String charLiteral(String value) {
        if (value.length() != 1) {
            throw new IllegalArgumentException(
                    "char parameter must contain exactly one character."
            );
        }

        return switch (value.charAt(0)) {
            case '\'' -> "'\\''";
            case '\\' -> "'\\\\'";
            case '\n' -> "'\\n'";
            case '\r' -> "'\\r'";
            case '\t' -> "'\\t'";
            case '\b' -> "'\\b'";
            case '\f' -> "'\\f'";
            default -> "'" + value + "'";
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