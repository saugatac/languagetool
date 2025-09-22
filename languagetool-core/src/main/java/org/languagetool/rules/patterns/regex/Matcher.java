package org.languagetool.rules.patterns.regex;

import org.joni.Option;
import org.joni.Region;
import org.joni.Regex;
import java.nio.charset.StandardCharsets;
import java.util.regex.MatchResult;

public abstract class Matcher {

    // Abstract methods to be implemented
    public abstract boolean find();
    public abstract boolean find(int start);
    public abstract boolean matches();
    public abstract String group(); // group(0)
    public abstract String group(int group);
    public abstract int groupCount();
    public abstract int start();
    public abstract int start(int group);
    public abstract int end();
    public abstract int end(int group);
    public abstract String replaceAll(String replacement);
    public abstract String replaceFirst(String replacement);
    public abstract Matcher reset(CharSequence input);
    public abstract Matcher reset();
    public abstract MatchResult toMatchResult();

    // Static helper method
    public static String quoteReplacement(String s) {
        return java.util.regex.Matcher.quoteReplacement(s);
    }
    
    // --- Implementation for standard Java (JVM) ---
    static class JavaMatcher extends Matcher {
        private java.util.regex.Matcher internalMatcher;
        JavaMatcher(java.util.regex.Matcher m) { this.internalMatcher = m; }
        @Override public boolean find() { return internalMatcher.find(); }
        @Override public boolean find(int s) { return internalMatcher.find(s); }
        @Override public boolean matches() { return internalMatcher.matches(); }
        @Override public String group() { return internalMatcher.group(); }
        @Override public String group(int g) { return internalMatcher.group(g); }
        @Override public int groupCount() { return internalMatcher.groupCount(); }
        @Override public int start() { return internalMatcher.start(); }
        @Override public int start(int g) { return internalMatcher.start(g); }
        @Override public int end() { return internalMatcher.end(); }
        @Override public int end(int g) { return internalMatcher.end(g); }
        @Override public String replaceAll(String r) { return internalMatcher.replaceAll(r); }
        @Override public String replaceFirst(String r) { return internalMatcher.replaceFirst(r); }
        @Override public Matcher reset(CharSequence i) { internalMatcher.reset(i); return this; }
        @Override public Matcher reset() { internalMatcher.reset(); return this; }
        @Override public MatchResult toMatchResult() { return internalMatcher.toMatchResult(); }
    }

    // --- Implementation for Joni (Android) ---
    static class JoniMatcher extends Matcher {
        private final Regex originalRegex;
        private org.joni.Matcher internalMatcher;
        private byte[] textBytes;
        private Region lastRegion;
        private int searchStart = 0;

        JoniMatcher(Regex regex, byte[] textBytes) {
            this.originalRegex = regex;
            this.textBytes = textBytes;
            this.internalMatcher = regex.matcher(textBytes);
        }

        @Override
        public boolean find() {
            int result = internalMatcher.search(searchStart, textBytes.length, Option.DEFAULT);
            if (result != -1) {
                this.lastRegion = internalMatcher.getRegion();
                // FINAL FIX: Add a null check for lastRegion before using it.
                if (this.lastRegion != null) {
                    this.searchStart = this.lastRegion.getEnd(0);
                    return true;
                }
            }
            // If we reach here, the match failed or the region was null.
            this.lastRegion = null;
            return false;
        }

        @Override
        public boolean find(int start) {
            this.searchStart = start;
            return find();
        }

        @Override
        public boolean matches() {
            int result = internalMatcher.match(0, textBytes.length, Option.DEFAULT);
            if (result != -1) {
                this.lastRegion = internalMatcher.getRegion();
                return this.lastRegion != null;
            }
            return false;
        }
        
        // This helper method is the standard way to handle state
        private void ensureMatchState() {
            if (lastRegion == null) {
                throw new IllegalStateException("No match found. Call find() or matches() first.");
            }
        }

        @Override public String group() { return group(0); }
        @Override public String group(int group) {
            ensureMatchState();
            if (group >= lastRegion.getNumRegs()) throw new IndexOutOfBoundsException("No group " + group);
            int start = lastRegion.getBeg(group);
            int end = lastRegion.getEnd(group);
            if (start == -1) return null;
            return new String(textBytes, start, end - start, StandardCharsets.UTF_8);
        }
        @Override public int groupCount() { return originalRegex.numberOfCaptures(); }
        @Override public int start() { return start(0); }
        @Override public int start(int group) { ensureMatchState(); return lastRegion.getBeg(group); }
        @Override public int end() { return end(0); }
        @Override public int end(int group) { ensureMatchState(); return lastRegion.getEnd(group); }

        @Override public String replaceAll(String r) {
            return new String(textBytes, StandardCharsets.UTF_8).replaceAll(originalRegex.toString(), r);
        }
        @Override public String replaceFirst(String r) {
            return new String(textBytes, StandardCharsets.UTF_8).replaceFirst(originalRegex.toString(), r);
        }
        @Override public Matcher reset(CharSequence input) {
            this.textBytes = input.toString().getBytes(StandardCharsets.UTF_8);
            this.internalMatcher = this.originalRegex.matcher(this.textBytes);
            return reset();
        }
        @Override public Matcher reset() {
            this.searchStart = 0;
            this.lastRegion = null;
            return this;
        }
        @Override public MatchResult toMatchResult() {
            ensureMatchState();
            final Region finalRegion = this.lastRegion;
            final String text = new String(textBytes, StandardCharsets.UTF_8);
            return new MatchResult() {
                @Override public int start() { return finalRegion.getBeg(0); }
                @Override public int start(int group) { return finalRegion.getBeg(group); }
                @Override public int end() { return finalRegion.getEnd(0); }
                @Override public int end(int group) { return finalRegion.getEnd(group); }
                @Override public String group() { return text.substring(start(), end()); }
                @Override public String group(int group) { return text.substring(start(group), end(group)); }
                @Override public int groupCount() { return finalRegion.getNumRegs() - 1; }
            };
        }
    }

}