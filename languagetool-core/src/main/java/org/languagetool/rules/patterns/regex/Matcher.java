package org.languagetool.rules.patterns.regex; // Your custom package

import org.joni.Option;
import org.joni.Region;

import java.nio.charset.StandardCharsets;

/**
 * A facade for the regex Matcher class with the SAME NAME as the original.
 */
public abstract class Matcher {

    public abstract boolean find();
    public abstract String group(int group);
    public abstract String replaceAll(String replacement);

    // --- Implementation for standard Java (JVM) ---
    static class JavaMatcher extends Matcher {
        private final java.util.regex.Matcher internalMatcher;

        JavaMatcher(java.util.regex.Matcher matcher) {
            this.internalMatcher = matcher;
        }

        @Override
        public boolean find() {
            return internalMatcher.find();
        }

        @Override
        public String group(int group) {
            return internalMatcher.group(group);
        }

        @Override
        public String replaceAll(String replacement) {
            return internalMatcher.replaceAll(replacement);
        }
    }

    // --- Implementation for Joni (Android) ---
    static class JoniMatcher extends Matcher {
        private final org.joni.Matcher internalMatcher;
        private final byte[] textBytes;
        private Region lastRegion;
        private int searchStart = 0;

        JoniMatcher(org.joni.Matcher matcher, byte[] textBytes) {
            this.internalMatcher = matcher;
            this.textBytes = textBytes;
        }

        @Override
        public boolean find() {
            int result = internalMatcher.search(searchStart, textBytes.length, Option.DEFAULT);
            if (result != -1) {
                this.lastRegion = internalMatcher.getRegion();
                // CORRECTED: Use direct public field access as per Javadoc
                this.searchStart = lastRegion.getEnd(0); 
                return true;
            }
            this.lastRegion = null;
            return false;
        }

        @Override
        public String group(int group) {
            // CORRECTED: Use direct public field access as per Javadoc
            if (lastRegion == null || group >= lastRegion.getNumRegs()) {
                throw new IndexOutOfBoundsException("No group " + group);
            }
            // CORRECTED: Use direct public field access as per Javadoc
            int start = lastRegion.getBeg(group);
            int end = lastRegion.getEnd(group);
            return new String(textBytes, start, end - start, StandardCharsets.UTF_8);
        }
        
        @Override
        public String replaceAll(String replacement) {
            searchStart = 0; 
            StringBuilder sb = new StringBuilder();
            int lastEnd = 0;
            while (find()) {
                // CORRECTED: Use direct public field access as per Javadoc
                int start = lastRegion.getBeg(0);
                sb.append(new String(textBytes, lastEnd, start - lastEnd, StandardCharsets.UTF_8));
                sb.append(replacement);
                // CORRECTED: Use direct public field access as per Javadoc
                lastEnd = lastRegion.getEnd(0);
            }
            sb.append(new String(textBytes, lastEnd, textBytes.length - lastEnd, StandardCharsets.UTF_8));
            return sb.toString();
        }
    }
}