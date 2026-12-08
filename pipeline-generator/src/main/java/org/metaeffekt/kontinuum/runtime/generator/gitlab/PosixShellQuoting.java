package org.metaeffekt.kontinuum.runtime.generator.gitlab;

import org.metaeffekt.kontinuum.runtime.placeholder.DeferredPlaceholder;

import java.util.Objects;

/**
 * Quotes literal arguments for POSIX-compatible shells.
 */
final class PosixShellQuoting {

    private PosixShellQuoting() {
    }

    static String quote(String argument) {
        Objects.requireNonNull(argument, "Shell argument must not be null.");
        if (argument.indexOf('\r') >= 0 || argument.indexOf('\n') >= 0 || argument.indexOf(0) >= 0) {
            throw new IllegalArgumentException("Shell arguments must not contain CR, LF, or NUL characters.");
        }
        return "'" + argument.replace("'", "'\"'\"'") + "'";
    }

    /**
     * Quotes an argument that may contain deferred placeholder references. Literal parts are single-quoted, deferred
     * references become double-quoted shell variable references, so the value is never part of the generated document.
     *
     * @param argument the argument to quote
     * @return the quoted argument
     */
    static String quoteTemplate(String argument) {
        Objects.requireNonNull(argument, "Shell argument must not be null.");
        if (!DeferredPlaceholder.contains(argument)) {
            return quote(argument);
        }

        StringBuilder quoted = new StringBuilder();
        int index = 0;

        while (index < argument.length()) {
            int start = argument.indexOf(DeferredPlaceholder.START, index);
            if (start < 0) {
                appendLiteral(quoted, argument.substring(index));
                break;
            }

            appendLiteral(quoted, argument.substring(index, start));

            int end = argument.indexOf(DeferredPlaceholder.END, start + 1);
            String key = end < 0 ? argument.substring(start + 1) : argument.substring(start + 1, end);
            quoted.append("\"").append("${").append(key).append("}\"");

            index = end < 0 ? argument.length() : end + 1;
        }

        return quoted.length() == 0 ? "''" : quoted.toString();
    }

    private static void appendLiteral(StringBuilder target, String literal) {
        if (!literal.isEmpty()) {
            target.append(quote(literal));
        }
    }
}
