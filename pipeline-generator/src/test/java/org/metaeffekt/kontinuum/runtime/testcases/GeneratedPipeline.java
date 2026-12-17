package org.metaeffekt.kontinuum.runtime.testcases;

import org.metaeffekt.kontinuum.runtime.models.shared.Processors;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A generated local or GitLab pipeline. Single steps of a local pipeline are found by their header line, the maven
 * invocations of both pipelines by their {@code mvn} lines.
 */
final class GeneratedPipeline {

    /** Each step of the local pipeline starts with {@code # --- <STAGE>: <processor id> (<context>) ----}. */
    private static final String STEP_HEADER_PREFIX = "# --- ";

    private final String content;
    private final List<PipelineStep> steps;

    GeneratedPipeline(String content) {
        this.content = content;
        this.steps = splitSteps(content);
    }

    /**
     * Returns the single step of a local pipeline that runs the given processor for the given context. Fails the test
     * if there is no such step or more than one.
     *
     * @param stage     the stage of the step
     * @param processor the processor, e.g. {@link Processors#COPY_INVENTORY}
     * @param context   the asset id, the report group or {@code pipeline}
     *
     * @return the step
     */
    PipelineStep step(Stage stage, Processors processor, String context) {
        assertHasSteps();
        String header = stepHeader(stage, processor, context);
        List<PipelineStep> matches = steps.stream().filter(step -> step.header().equals(header)).toList();
        assertEquals(1, matches.size(), "Expected exactly one step [" + header + "], steps of the pipeline:\n"
                                        + String.join("\n", steps.stream().map(PipelineStep::header).toList()));
        return matches.get(0);
    }

    /**
     * Returns the local pipeline up to and including the given step, so a system test can stop before steps it cannot
     * execute. Fails the test if there is no such step or more than one.
     *
     * @param stage     the stage of the last step
     * @param processor the processor of the last step
     * @param context   the asset id, the report group or {@code pipeline}
     *
     * @return the script up to the header of the following step
     */
    String until(Stage stage, Processors processor, String context) {
        PipelineStep last = step(stage, processor, context);
        int next = steps.indexOf(last) + 1;
        if (next == steps.size()) {
            return content;
        }
        int lastHeaderEnd = content.indexOf(last.header()) + last.header().length();
        int nextHeaderStart = content.indexOf(steps.get(next).header(), lastHeaderEnd);
        return content.substring(0, nextHeaderStart);
    }

    /**
     * Fails the test if the local pipeline contains a step of the given stage.
     *
     * @param stage the stage that must not have steps
     */
    void assertNoSteps(Stage stage) {
        assertHasSteps();
        String stagePrefix = STEP_HEADER_PREFIX + stage.name() + ":";
        List<String> headers = steps.stream().map(PipelineStep::header)
                .filter(header -> header.startsWith(stagePrefix)).toList();
        assertTrue(headers.isEmpty(), "Expected no steps of stage " + stage + ", but found: " + headers);
    }

    /**
     * Fails the test if the local pipeline contains a step that runs the given processor for the given context.
     *
     * @param stage     the stage of the step
     * @param processor the processor, e.g. {@link Processors#SCAN_DIRECTORY}
     * @param context   the asset id, the report group or {@code pipeline}
     */
    void assertNoStep(Stage stage, Processors processor, String context) {
        assertHasSteps();
        String header = stepHeader(stage, processor, context);
        assertTrue(steps.stream().noneMatch(step -> step.header().equals(header)),
                "Expected no step [" + header + "]:\n" + content);
    }

    /**
     * Returns the single maven invocation of the given processor that passes all given parameters. Works for local
     * and GitLab pipelines. Fails the test if there is no such invocation or more than one.
     *
     * @param processor  the processor, e.g. {@link Processors#CREATE_DOCUMENT}
     * @param parameters parameters the invocation must pass, e.g. {@code parameter("param.asset.id", "a")}
     *
     * @return the invocation
     */
    PipelineStep mavenInvocation(Processors processor, String... parameters) {
        List<String> expectedParameters = List.of(parameters);
        List<PipelineStep> matches = mavenInvocations(processor).stream()
                .filter(invocation -> invocation.lines().containsAll(expectedParameters))
                .toList();
        assertEquals(1, matches.size(), "Expected exactly one invocation of " + processor.getPath() + " with "
                                        + expectedParameters + ":\n" + content);
        return matches.get(0);
    }

    /**
     * Returns all maven invocations of the given processor. Works for local and GitLab pipelines. Each invocation
     * has the {@code mvn} line as header and all lines of the invocation, including the {@code mvn} line, as lines.
     *
     * @param processor the processor, e.g. {@link Processors#INVENTORY_TO_SPDX}
     *
     * @return the invocations, empty if the pipeline does not invoke the processor
     */
    List<PipelineStep> mavenInvocations(Processors processor) {
        return mavenInvocations().stream()
                .filter(invocation -> invocation.header().contains(processor.getPath()))
                .toList();
    }

    /**
     * Returns a parameter as the pipelines pass it to a processor, e.g. {@code -Dparam.asset.id='a'}.
     *
     * @param key   the key of the parameter
     * @param value the value of the parameter
     *
     * @return the parameter
     */
    static String parameter(String key, Object value) {
        return "-D" + key + "='" + value + "'";
    }

    @Override
    public String toString() {
        return content;
    }

    /**
     * Splits the pipeline into its maven invocations. Each invocation starts with a line beginning with {@code mvn}
     * and continues as long as the previous line ends with a line continuation. The lines are trimmed and stripped of
     * the line continuation, so local and GitLab pipelines yield the same parameter lines.
     */
    private List<PipelineStep> mavenInvocations() {
        List<PipelineStep> invocations = new ArrayList<>();
        List<String> current = null;
        boolean continued = false;

        for (String line : content.lines().toList()) {
            String trimmed = line.trim();
            if (continued) {
                current.add(stripContinuation(trimmed));
            } else if (trimmed.startsWith("mvn ")) {
                String mavenLine = stripContinuation(trimmed);
                current = new ArrayList<>();
                current.add(mavenLine);
                invocations.add(new PipelineStep(mavenLine, current));
            } else {
                current = null;
            }
            continued = current != null && trimmed.endsWith("\\");
        }
        return invocations;
    }

    /**
     * Steps are only found in a local pipeline. Without this check, a step query on a GitLab pipeline would fail with
     * an empty list of steps, and {@link #assertNoSteps(Stage)} would always pass.
     */
    private void assertHasSteps() {
        assertFalse(steps.isEmpty(), "The pipeline has no step headers. Only local pipelines are split into steps, "
                                     + "use mavenInvocation(...) for GitLab pipelines.");
    }

    /**
     * Splits a local pipeline into its steps. Each step starts with a header line and ends before the next header
     * line. A GitLab pipeline has no header lines and therefore no steps.
     */
    private static List<PipelineStep> splitSteps(String content) {
        List<PipelineStep> steps = new ArrayList<>();
        List<String> lines = null;
        for (String line : content.lines().toList()) {
            if (line.startsWith(STEP_HEADER_PREFIX)) {
                lines = new ArrayList<>();
                steps.add(new PipelineStep(line, lines));
            } else if (lines != null) {
                lines.add(line);
            }
        }
        return steps;
    }

    private static String stepHeader(Stage stage, Processors processor, String context) {
        return STEP_HEADER_PREFIX + stage.name() + ": " + processor.getId() + " (" + context + ") ----";
    }

    private static String stripContinuation(String line) {
        return line.endsWith("\\") ? line.substring(0, line.length() - 1).trim() : line;
    }

    /**
     * A step of a local pipeline or a maven invocation of a local or GitLab pipeline: the header line and the lines of
     * the processor invocation.
     */
    record PipelineStep(String header, List<String> lines) {

        /**
         * Fails the test if the step does not pass the parameter {@code -D<key>='<value>'}.
         */
        void assertParameter(String key, Object value) {
            assertContains(parameter(key, value));
        }

        /**
         * Fails the test if the step does not pass the parameter {@code -D<key>=}, whatever its value.
         */
        void assertHasParameter(String key) {
            assertContains("-D" + key + "=");
        }

        /**
         * Fails the test if the step passes a parameter whose key starts with the given text, e.g.
         * {@code param.report.period.} for all parameters of the report period.
         */
        void assertNoParameter(String keyPrefix) {
            String unexpected = "-D" + keyPrefix;
            assertTrue(lines.stream().noneMatch(line -> line.contains(unexpected)),
                    "Step [" + header + "] expected not to contain [" + unexpected + "]:\n" + String.join("\n", lines));
        }

        /**
         * Fails the test if no line of the step contains the expected text.
         */
        void assertContains(String expected) {
            assertTrue(lines.stream().anyMatch(line -> line.contains(expected)),
                    "Step [" + header + "] expected to contain [" + expected + "]:\n" + String.join("\n", lines));
        }
    }
}
