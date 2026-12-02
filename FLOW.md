# Visualizer Engine Flow

## Purpose

The engine accepts Java source and method input through JSON on standard input, runs the requested method, and traces its execution as JSON on standard output.

## Request shape

```json
{
  "code": "class Solution { public int solve(int n) { int x = n * 2; return x; } }",
  "methodName": "solve",
  "params": [
    { "name": "n", "type": "int" }
  ],
  "input": {
    "n": 7
  }
}
```

Supported parameter types are currently `int` and `int[]`.

## Execution flow

```text
JSON on stdin
    |
    v
Main.readRequest()
    |
    v
SourceFileService.saveSource()
    |
    +--> Creates a temporary workspace
    +--> Writes the submitted code to Solution.java
    |
    v
HarnessGenerator.generate()
    |
    +--> Creates parameter declarations
    +--> Creates a Main.java test harness
    +--> Calls new Solution().<methodName>(parameters)
    |
    v
CompilerService.compile()
    |
    +--> Success --> Continue tracing
    |
    +--> Failure --> Return { "error", "compileErrors" } JSON
    |
    v
Tracer.trace()
    |
    +--> Launch Main in a debuggee JVM
    +--> Wait for Solution to load
    +--> Set an entry breakpoint on the requested method
    +--> Capture each line and local variables
    +--> Capture the method return value
    |
    v
JSON result on stdout
```

## Response shape

```json
{
  "steps": [
    {
      "event": "line",
      "line": 12,
      "locals": {},
      "heap": {}
    },
    {
      "event": "return",
      "line": 14,
      "returnValue": 14,
      "locals": {},
      "heap": {}
    }
  ],
  "output": 14
}
```

Array values are represented as references inside a trace step, with their data stored in `heap`. Primitive and final array results are kept JSON-friendly.

## Main classes

| Class | Responsibility |
| --- | --- |
| `Main` | Reads input, coordinates services, and writes the final JSON |
| `SourceFileService` | Creates the temporary workspace and `Solution.java` |
| `HarnessGenerator` | Creates `Main.java` from parameters and method name |
| `CompilerService` | Compiles source and collects diagnostics |
| `Tracer` | Runs JDI tracing and creates trace snapshots |
| `ExecutionRequestDto` | Defines the JSON request contract |
| `ParamDto` | Defines one method parameter and its Java type |

## Adding a feature

- Add a new parameter type in `HarnessGenerator.literal(...)`.
- Add a new request field in `ExecutionRequestDto`.
- Extend the trace event model in `Tracer.snapshot(...)`.
- Add a new compile option or diagnostic rule in `CompilerService`.
- Keep JSON-only process output in `Main`; send diagnostics and debug process messages to standard error or omit them.
