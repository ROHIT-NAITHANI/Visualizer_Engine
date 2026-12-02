package org.example;

import com.sun.jdi.*;
import com.sun.jdi.connect.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;

import java.io.OutputStream;
import java.nio.file.Path;
import java.util.*;

public class Tracer {

    public record TraceResult(List<Map<String, Object>> steps, Object output) {}

    public TraceResult trace(Path workspace, String methodName) throws Exception {

        List<Map<String, Object>> steps = new ArrayList<>();
        Object output = null;
        int entryDepth = -1;

        // 1. Launch the target JVM
        LaunchingConnector connector =
                Bootstrap.virtualMachineManager().defaultConnector();

        Map<String, Connector.Argument> args = connector.defaultArguments();
        args.get("main").setValue("Main");
        args.get("options").setValue("-cp \"" + workspace.toAbsolutePath() + "\"");

        VirtualMachine vm = connector.launch(args);
        drainProcessStream(vm.process().getInputStream());
        drainProcessStream(vm.process().getErrorStream());

        // 3. Notify me when Solution is loaded
        ClassPrepareRequest prepareRequest =
                vm.eventRequestManager().createClassPrepareRequest();
        prepareRequest.addClassFilter("Solution");
        prepareRequest.setSuspendPolicy(EventRequest.SUSPEND_ALL);
        prepareRequest.enable();

        // 4. Event loop
        try {
            while (true) {
                EventSet events = vm.eventQueue().remove();

                for (Event event : events) {

                    if (event instanceof ClassPrepareEvent e) {

                        var methods = e.referenceType().methodsByName(methodName);
                        if (methods.isEmpty()) {
                            vm.exit(1);
                            throw new IllegalArgumentException("Method not found: " + methodName);
                        }

                        Method method = methods.get(0);
                        if (method.isAbstract() || method.isNative()
                                || method.allLineLocations().isEmpty()) {
                            vm.exit(1);
                            throw new IllegalArgumentException("Method has no executable source lines.");
                        }

                        BreakpointRequest breakpoint = vm.eventRequestManager()
                                .createBreakpointRequest(method.location());
                        breakpoint.setSuspendPolicy(EventRequest.SUSPEND_ALL);
                        breakpoint.enable();

                    } else if (event instanceof BreakpointEvent e) {

                        e.request().disable();                    // first call only
                        entryDepth = e.thread().frameCount();     // to recognise the matching return

                        MethodExitRequest exit = vm.eventRequestManager().createMethodExitRequest();
                        exit.addClassFilter("Solution");
                        exit.setSuspendPolicy(EventRequest.SUSPEND_ALL);
                        exit.enable();

                        steps.add(snapshot(e.thread().frame(0), "line", null));
                        stepOnce(vm, e.thread());

                    } else if (event instanceof StepEvent e) {

                        vm.eventRequestManager().deleteEventRequest(e.request());

                        // Left Solution: stop stepping (the chain ends here)
                        if (!e.location().declaringType().name().equals("Solution")) {
                            continue;
                        }

                        steps.add(snapshot(e.thread().frame(0), "line", null));
                        stepOnce(vm, e.thread());

                    } else if (event instanceof MethodExitEvent e) {

                        // Only the entry method's own return, not recursive calls
                        if (e.method().name().equals(methodName)
                                && e.thread().frameCount() == entryDepth) {

                            output = plain(e.returnValue());
                            steps.add(snapshot(e.thread().frame(0), "return", output));
                        }
                    }
                }

                events.resume();
            }
        } catch (VMDisconnectedException done) {
            // The target JVM has completed and its event queue is closed.
        }

        return new TraceResult(steps, output);
    }

    private void drainProcessStream(java.io.InputStream input) {
        Thread drainThread = new Thread(() -> {
            try (input) {
                input.transferTo(OutputStream.nullOutputStream());
            } catch (Exception ignored) {
                // Process streams close naturally when the debuggee exits.
            }
        });
        drainThread.setDaemon(true);
        drainThread.start();
    }

    // One step = current line + locals + heap
    private Map<String, Object> snapshot(StackFrame frame, String kind, Object returnValue)
            throws Exception {

        Map<String, Object> locals = new LinkedHashMap<>();
        Map<String, Object> heap = new LinkedHashMap<>();

        try {
            for (LocalVariable v : frame.visibleVariables()) {
                locals.put(v.name(), encode(frame.getValue(v), heap));
            }
        } catch (AbsentInformationException e) {
            System.err.println("Debug information unavailable for local variables.");
        }

        Map<String, Object> step = new LinkedHashMap<>();
        step.put("event", kind);
        step.put("line", frame.location().lineNumber());
        if (kind.equals("return")) step.put("returnValue", returnValue);
        step.put("locals", locals);
        step.put("heap", heap);
        return step;
    }

    // Value -> plain JSON-friendly object (arrays become {"ref": id} + heap entry)
    private Object encode(Value v, Map<String, Object> heap) {
        if (v == null || v instanceof VoidValue) return null;
        if (v instanceof BooleanValue b) return b.value();
        if (v instanceof CharValue c) return String.valueOf(c.value());
        if (v instanceof FloatValue || v instanceof DoubleValue)
            return ((PrimitiveValue) v).doubleValue();
        if (v instanceof PrimitiveValue p) return p.longValue();
        if (v instanceof StringReference s) return s.value();

        if (v instanceof ArrayReference a) {
            String id = String.valueOf(a.uniqueID());
            if (!heap.containsKey(id)) {
                List<Object> items = new ArrayList<>();
                Map<String, Object> obj = new LinkedHashMap<>();
                obj.put("type", a.type().name());
                obj.put("values", items);
                heap.put(id, obj);   // put before filling, so cycles can't loop
                for (int i = 0; i < Math.min(a.length(), 100); i++) {
                    items.add(encode(a.getValue(i), heap));
                }
            }
            return Map.of("ref", id);
        }

        return Map.of("unsupported", v.type().name());
    }

    // Same as encode, but for the final output: arrays become plain lists
    @SuppressWarnings("unchecked")
    private Object plain(Value v) {
        Map<String, Object> heap = new LinkedHashMap<>();
        Object encoded = encode(v, heap);
        if (encoded instanceof Map<?, ?> m && m.containsKey("ref")) {
            return ((Map<String, Object>) heap.get(m.get("ref"))).get("values");
        }
        return encoded;
    }

    private void stepOnce(VirtualMachine vm, ThreadReference thread) {
        StepRequest step = vm.eventRequestManager()
                .createStepRequest(thread, StepRequest.STEP_LINE, StepRequest.STEP_OVER);
        step.addCountFilter(1);
        step.setSuspendPolicy(EventRequest.SUSPEND_ALL);
        step.enable();
    }
}