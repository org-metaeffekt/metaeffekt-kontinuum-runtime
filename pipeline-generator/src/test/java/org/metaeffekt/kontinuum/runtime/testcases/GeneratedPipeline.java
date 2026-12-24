package org.metaeffekt.kontinuum.runtime.testcases;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds;
import org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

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
     * Returns the single execution of the given processor for the given context in a local pipeline. Fails the test if
     * there is none or more than one. Use {@link #findSteps} for processors that run several times.
     *
     * @param stage       the stage of the execution
     * @param processorId the id of the processor, e.g. {@link ProcessorIds#COPY_INVENTORY}
     * @param context     the asset id, the report group or {@code pipeline}
     *
     * @return the execution
     */
    PipelineStep step(Stage stage, ProcessorIds processorId, String context) {
        List<PipelineStep> matches = findSteps(stage, processorId, context);
        assertEquals(1, matches.size(), "Expected exactly one step [" + buildStepHeaderLine(stage, processorId, context)
                                        + "], steps of the pipeline:\n" + listAllStepHeaderLines());
        return matches.get(0);
    }

    /**
     * Returns all executions of the given processor for the given context in a local pipeline, in the order they run.
     *
     * @param stage       the stage of the executions
     * @param processorId the id of the processor
     * @param context     the asset id, the report group or {@code pipeline}
     *
     * @return the executions, empty if the processor does not run
     */
    List<PipelineStep> findSteps(Stage stage, ProcessorIds processorId, String context) {
        assertHasSteps();
        String header = buildStepHeaderLine(stage, processorId, context);
        return steps.stream().filter(step -> step.header().equals(header)).toList();
    }

    /**
     * Fails the test unless both processors run for the given context and every execution of the first one comes before
     * every execution of the second one.
     *
     * @param stage   the stage of both processors
     * @param first   the id of the processor that has to run first
     * @param second  the id of the processor that has to run afterwards
     * @param context the asset id, the report group or {@code pipeline}
     */
    void assertRunsBefore(Stage stage, ProcessorIds first, ProcessorIds second, String context) {
        List<Integer> firstIndexes = findStepIndexes(stage, first, context);
        List<Integer> secondIndexes = findStepIndexes(stage, second, context);
        assertTrue(!firstIndexes.isEmpty() && !secondIndexes.isEmpty()
                   && firstIndexes.get(firstIndexes.size() - 1) < secondIndexes.get(0),
                "Expected [" + buildStepHeaderLine(stage, first, context) + "] to run before [" + buildStepHeaderLine(stage, second, context)
                + "], steps of the pipeline:\n" + listAllStepHeaderLines());
    }

    /**
     * Returns the local pipeline up to and including the given step, so a system test can stop before steps it cannot
     * execute. Fails the test if there is no such step or more than one.
     *
     * @param stage       the stage of the last step
     * @param processorId the id of the processor of the last step
     * @param context     the asset id, the report group or {@code pipeline}
     *
     * @return the script up to the header of the following step
     */
    String until(Stage stage, ProcessorIds processorId, String context) {
        PipelineStep last = step(stage, processorId, context);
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
     * Returns the single maven invocation of the given processor pom. Works for local and GitLab pipelines. Fails the
     * test if there is no such invocation or more than one.
     *
     * @param pom the processor pom, e.g. {@code report/report_create-document.xml}
     *
     * @return the invocation
     */
    PipelineStep mavenInvocation(String pom) {
        return requireExactlyOne(findMavenInvocationsOfPom(pom), pom);
    }

    /**
     * Returns the single maven invocation of the given processor pom that passes the property with the given value.
     *
     * @param pom   the processor pom
     * @param key   a property the invocation must pass, e.g. {@link ProcessorParameterKey#PARAM_ASSET_ID}
     * @param value the value of the property
     *
     * @return the invocation
     */
    PipelineStep mavenInvocation(String pom, ProcessorParameterKey key, Object value) {
        List<PipelineStep> matches = findMavenInvocationsOfPom(pom).stream()
                .filter(invocation -> invocation.hasProperty(key, value))
                .toList();
        return requireExactlyOne(matches, pom + " with " + key + "=" + value);
    }

    /**
     * Returns all maven invocations of the given processor pom. Works for local and GitLab pipelines.
     *
     * @param pom the processor pom
     *
     * @return the invocations, empty if the pom is not invoked
     */
    List<PipelineStep> findMavenInvocationsOfPom(String pom) {
        return mavenInvocations().stream().filter(invocation -> invocation.header().contains(pom)).toList();
    }

    /**
     * Splits the pipeline into its maven invocations. Each invocation starts with a line beginning with {@code mvn}
     * and continues as long as the previous line ends with a line continuation. The lines are trimmed and stripped of
     * the line continuation, so local and GitLab pipelines yield the same property lines.
     *
     * @return all maven invocations, described by their {@code mvn} line
     */
    List<PipelineStep> mavenInvocations() {
        List<PipelineStep> invocations = new ArrayList<>();
        List<String> current = null;
        boolean continued = false;

        for (String line : content.lines().toList()) {
            String trimmed = line.trim();
            if (continued) {
                current.add(stripContinuation(trimmed));
            } else if (trimmed.startsWith("mvn ")) {
                current = new ArrayList<>();
                current.add(stripContinuation(trimmed));
                invocations.add(new PipelineStep(current.get(0), current));
            } else {
                current = null;
            }
            continued = current != null && trimmed.endsWith("\\");
        }
        return invocations;
    }

    private PipelineStep requireExactlyOne(List<PipelineStep> matches, String expected) {
        assertEquals(1, matches.size(), "Expected exactly one invocation of " + expected + ":\n" + content);
        return matches.get(0);
    }

    private List<Integer> findStepIndexes(Stage stage, ProcessorIds processorId, String context) {
        assertHasSteps();
        String header = buildStepHeaderLine(stage, processorId, context);
        return IntStream.range(0, steps.size())
                .filter(i -> steps.get(i).header().equals(header))
                .boxed()
                .toList();
    }

    private String listAllStepHeaderLines() {
        return String.join("\n", steps.stream().map(PipelineStep::header).toList());
    }

    private static String buildStepHeaderLine(Stage stage, ProcessorIds processorId, String context) {
        return STEP_HEADER_PREFIX + stage.name() + ": " + processorId + " (" + context + ") ----";
    }

    @Override
    public String toString() {
        return content;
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

    private static String stripContinuation(String line) {
        return line.endsWith("\\") ? line.substring(0, line.length() - 1).trim() : line;
    }

    /**
     * One execution of a processor: a step of a local pipeline, described by its header line, or a maven invocation of
     * a local or GitLab pipeline, described by its {@code mvn} line.
     */
    record PipelineStep(String header, List<String> lines) {

        /**
         * Returns whether the execution passes the property, i.e. {@code -D<key>=<value>}.
         */
        boolean hasProperty(ProcessorParameterKey key) {
            return findPropertyValue(key).isPresent();
        }

        /**
         * Returns whether the execution passes the property with exactly the given value.
         */
        boolean hasProperty(ProcessorParameterKey key, Object value) {
            return findPropertyValue(key).filter(String.valueOf(value)::equals).isPresent();
        }

        /**
         * Returns the value of the property without its surrounding single quotes. Fails the test if the execution does
         * not pass the property.
         */
        String getPropertyValue(ProcessorParameterKey key) {
            return findPropertyValue(key).orElseGet(() -> fail("Missing property " + key + " in " + this));
        }

        /**
         * Fails the test if the execution does not pass the property with the given value.
         */
        void assertParameter(ProcessorParameterKey key, Object value) {
            assertEquals(String.valueOf(value), getPropertyValue(key), "Property " + key + " of " + this);
        }

        /**
         * Fails the test if no line of the execution contains the expected text.
         */
        void assertContains(String expected) {
            assertTrue(lines.stream().anyMatch(line -> line.contains(expected)),
                    "Expected [" + expected + "] in " + this);
        }

        private Optional<String> findPropertyValue(ProcessorParameterKey key) {
            String prefix = "-D" + key + "=";
            return lines.stream()
                    .map(line -> stripContinuation(line.trim()))
                    .filter(line -> line.startsWith(prefix))
                    .map(line -> unquote(line.substring(prefix.length())))
                    .findFirst();
        }

        private static String unquote(String value) {
            boolean quoted = value.length() > 1 && value.startsWith("'") && value.endsWith("'");
            return quoted ? value.substring(1, value.length() - 1) : value;
        }

        @Override
        public String toString() {
            return "[" + header + "]:\n" + String.join("\n", lines);
        }
    }
}
