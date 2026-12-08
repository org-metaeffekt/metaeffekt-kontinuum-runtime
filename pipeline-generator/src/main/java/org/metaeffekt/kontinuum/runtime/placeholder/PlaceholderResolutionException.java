package org.metaeffekt.kontinuum.runtime.placeholder;

import java.util.List;

/**
 * Thrown when the placeholders of a pipeline configuration cannot be resolved.
 * <p>
 * The exception aggregates all problems found while walking the configuration, so a single run reports every missing
 * placeholder and every invalid usage instead of only the first one.
 */
public class PlaceholderResolutionException extends RuntimeException {

    private final List<String> problems;

    /**
     * Creates an exception for the given problems.
     *
     * @param problems the individual problems, one entry per problem
     */
    public PlaceholderResolutionException(List<String> problems) {
        super(buildMessage(problems));
        this.problems = List.copyOf(problems);
    }

    /**
     * The individual problems that caused this exception.
     *
     * @return the problems, never null and never modified afterwards
     */
    public List<String> getProblems() {
        return problems;
    }

    private static String buildMessage(List<String> problems) {
        StringBuilder message = new StringBuilder("Pipeline configuration contains unresolvable placeholders:");
        for (String problem : problems) {
            message.append(System.lineSeparator()).append("  - ").append(problem);
        }
        return message.toString();
    }
}
