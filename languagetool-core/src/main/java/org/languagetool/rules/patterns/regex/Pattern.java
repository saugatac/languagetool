package org.languagetool.rules.patterns.regex; // Your custom package

import java.nio.charset.StandardCharsets;
import org.joni.Regex; // CORRECTED IMPORT

/**
 * A facade for the regex Pattern class with the SAME NAME as the original.
 * It uses the standard java.util.regex on the JVM and Joni on Android.
 */
public abstract class Pattern {

    private static final boolean IS_ANDROID = System.getProperty("java.vendor").toLowerCase().contains("android");

    public static Pattern compile(String regex) {
        if (IS_ANDROID) {
            return new JoniPattern(regex);
        } else {
            return new JavaPattern(regex);
        }
    }

    public abstract Matcher matcher(String text);

    // --- Implementation for standard Java (JVM) ---
    private static class JavaPattern extends Pattern {
        private final java.util.regex.Pattern internalPattern;

        JavaPattern(String regex) {
            this.internalPattern = java.util.regex.Pattern.compile(regex);
        }

        @Override
        public Matcher matcher(String text) {
            return new Matcher.JavaMatcher(this.internalPattern.matcher(text));
        }
    }

    // --- Implementation for Joni (Android) ---
    private static class JoniPattern extends Pattern {
        private final Regex internalRegex;

        JoniPattern(String regex) {
            byte[] regexBytes = regex.getBytes(StandardCharsets.UTF_8);
            this.internalRegex = new Regex(regexBytes);
        }

        @Override
        public Matcher matcher(String text) {
            byte[] textBytes = text.getBytes(StandardCharsets.UTF_8);
            return new Matcher.JoniMatcher(this.internalRegex.matcher(textBytes), textBytes);
        }
    }
}