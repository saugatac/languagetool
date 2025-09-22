package org.languagetool.rules.patterns.regex;

import java.nio.charset.StandardCharsets;

import org.jcodings.specific.UTF8Encoding;
import org.joni.Option;
import org.joni.Regex;

import io.grpc.netty.shaded.io.netty.util.internal.SystemPropertyUtil;

public abstract class Pattern {

    // --- Add constants to match the original API ---
    public static final int CASE_INSENSITIVE = java.util.regex.Pattern.CASE_INSENSITIVE;
    public static final int UNICODE_CASE = java.util.regex.Pattern.UNICODE_CASE;
    public static final int DOTALL = java.util.regex.Pattern.DOTALL;
    public static final int LITERAL = java.util.regex.Pattern.LITERAL;

    private static final boolean IS_ANDROID = System.getProperty("java.vendor").toLowerCase().contains("android");

    public static Pattern compile(String regex) {
        try{
            return compile(regex, 0);
            } catch (Exception e) {
                // System.err.println("Error compiling regex: " + regex);
            throw new RuntimeException("Error compiling regex: " + regex, e);
            }
    }

    public static Pattern compile(String regex, int flags) {
        // System.out.println("Compiling regex: " + regex + " with flags: " + flags);
        // try{
        // if (IS_ANDROID) {
            return new JoniPattern(regex, flags);
        // } else {
        //     return new JavaPattern(regex, flags);
        // }
        // } catch (Exception e) {
        //     System.err.println("Error compiling regex: " + regex);
        //     throw new RuntimeException("Error compiling regex: " + regex, e);
        // }
    }

    public static String quote(String s) {
        return java.util.regex.Pattern.quote(s);
    }
    
    public static boolean matches(String regex, CharSequence input) {
        return Pattern.compile(regex).matcher(input).matches();
    }

    public abstract Matcher matcher(CharSequence text);
    public abstract String[] split(CharSequence text);
    public abstract String pattern();
    public abstract int flags();


    // --- Implementation for standard Java (JVM) ---
    private static class JavaPattern extends Pattern {
        private final java.util.regex.Pattern internalPattern;
        JavaPattern(String regex, int flags) { this.internalPattern = java.util.regex.Pattern.compile(regex, flags); }
        @Override public Matcher matcher(CharSequence text) { return new Matcher.JavaMatcher(this.internalPattern.matcher(text)); }
        @Override public String[] split(CharSequence text) { return this.internalPattern.split(text); }
        @Override public String pattern() { return this.internalPattern.pattern(); }
        @Override public int flags() { return this.internalPattern.flags(); }
    }

    // --- Implementation for Joni (Android) ---
    private static class JoniPattern extends Pattern {
        private final Regex internalRegex;
        private final String originalRegex;
        private final int originalFlags;

        JoniPattern(String regex, int flags) {
            String compatibleRegex = regex;
            
            // --- FIX FOR UNSUPPORTED FLAGS & TYPOS ---
            if (compatibleRegex.startsWith("(?U)")) {
                compatibleRegex = compatibleRegex.substring(4); 
            }
            // NEW FIX: Add a check for the "(?)" typo
            if (compatibleRegex.startsWith("(?)")) {
                // Assume it was meant to be (?i) and treat it as case-insensitive.
                // We remove the flag and the code below will handle making it case-insensitive.
                compatibleRegex = compatibleRegex.substring(3);
                flags |= CASE_INSENSITIVE; // Force case-insensitivity for this pattern
            }
            // ===================================
            
            // --- FIX FOR UNICODE PROPERTIES ---
            if (compatibleRegex.contains("\\p{IsPunctuation}")) {
                compatibleRegex = compatibleRegex.replace("\\p{IsPunctuation}", "\\p{Punct}");
            }

            if (compatibleRegex.contains("\\p{script=latin}")) {
                // Replace the Unicode script with the basic A-Z character set
                compatibleRegex = compatibleRegex.replace("\\p{script=latin}", "a-zA-Z");
            }


            this.originalRegex = regex;
            this.originalFlags = flags;
            byte[] regexBytes = compatibleRegex.getBytes(StandardCharsets.UTF_8);
            
            int joniOptions = Option.DEFAULT;
            if ((flags & CASE_INSENSITIVE) != 0) joniOptions |= Option.IGNORECASE;
            if ((flags & DOTALL) != 0) joniOptions |= Option.MULTILINE;
            
            this.internalRegex = new Regex(regexBytes, 0, regexBytes.length, joniOptions, UTF8Encoding.INSTANCE);
        }


        @Override
        public Matcher matcher(CharSequence text) {
            byte[] textBytes = text.toString().getBytes(StandardCharsets.UTF_8);
            return new Matcher.JoniMatcher(this.internalRegex, textBytes);
        }
        @Override
        public String[] split(CharSequence text) {
             return text.toString().split(this.originalRegex);
        }
        @Override public String pattern() { return this.originalRegex; }
        @Override public int flags() { return this.originalFlags; }
    }
}