package com.tg.sdh.schema;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Parsed semantic version (major.minor.patch). Immutable value object; comparison is numeric per
 * component, so {@code 1.10.0 > 1.9.0} unlike lexicographic string comparison.
 *
 * @param major breaking-change count
 * @param minor backward-compatible feature count
 * @param patch backward-compatible fix count
 */
public record SemanticVersion(int major, int minor, int patch) implements Comparable<SemanticVersion> {

    /** Strict {@code major.minor.patch}; no pre-release or build suffixes are accepted. */
    public static final Pattern FORMAT = Pattern.compile("^(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)$");

    public SemanticVersion {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("version components must be non-negative");
        }
    }

    /** Parses and validates {@code text}; returns null when the string is not exact semver. */
    public static SemanticVersion parse(String text) {
        if (text == null || !FORMAT.matcher(text).matches()) {
            return null;
        }
        String[] parts = text.split("\\.");
        return new SemanticVersion(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    @Override
    public int compareTo(SemanticVersion other) {
        int c = Integer.compare(major, other.major);
        if (c != 0) {
            return c;
        }
        c = Integer.compare(minor, other.minor);
        return c != 0 ? c : Integer.compare(patch, other.patch);
    }

    public String rendered() {
        return major + "." + minor + "." + patch;
    }

    @Override
    public String toString() {
        return rendered();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SemanticVersion that)) {
            return false;
        }
        return major == that.major && minor == that.minor && patch == that.patch;
    }

    @Override
    public int hashCode() {
        return Objects.hash(major, minor, patch);
    }
}
