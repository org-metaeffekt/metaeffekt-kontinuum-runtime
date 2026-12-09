package org.metaeffekt.kontinuum.runtime.placeholder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Marks placeholder references whose values must not be written into a generated pipeline document.
 * <p>
 * A deferred reference is encoded as {@link #START} + key + {@link #END} inside a configuration value. Generators
 * translate the marker into a reference that is resolved by the execution environment, for example a shell variable
 * reference in a generated GitLab job. The markers use characters of the Unicode private use area so that they
 * survive JSON serialization and path joining, which both leave them untouched.
 * <p>
 * Values and configuration strings must not contain the marker characters; the placeholder resolver rejects them.
 */
public final class DeferredPlaceholder {

    /** Character that opens a deferred reference. */
    public static final char START = '\uE000';

    /** Character that closes a deferred reference. */
    public static final char END = '\uE001';

    private DeferredPlaceholder() {
    }

    /**
     * Encodes the given key as a deferred reference.
     *
     * @param key the placeholder key to defer
     * @return the encoded reference
     */
    public static String encode(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return START + key + END;
    }

    /**
     * Whether the given value contains at least one deferred reference.
     *
     * @param value the value to inspect, may be null
     * @return true if the value contains a deferred reference
     */
    public static boolean contains(String value) {
        return value != null && value.indexOf(START) >= 0;
    }

    /**
     * Whether the given value contains one of the reserved marker characters.
     *
     * @param value the value to inspect, may be null
     * @return true if the value contains a marker character
     */
    public static boolean containsMarker(String value) {
        return value != null && (value.indexOf(START) >= 0 || value.indexOf(END) >= 0);
    }

    /**
     * Collects the keys of all deferred references of a value in order of appearance.
     *
     * @param value the value to inspect, may be null
     * @return the referenced keys, never null
     */
    public static List<String> keys(String value) {
        List<String> keys = new ArrayList<>();
        if (value == null) {
            return keys;
        }

        int index = 0;
        while (index < value.length()) {
            int start = value.indexOf(START, index);
            if (start < 0) {
                break;
            }
            int end = value.indexOf(END, start + 1);
            if (end < 0) {
                keys.add(value.substring(start + 1));
                break;
            }
            keys.add(value.substring(start + 1, end));
            index = end + 1;
        }
        return keys;
    }
}
