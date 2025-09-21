import org.xml.sax.Attributes;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;

public class RuleValidator {

    public static void main(String[] args) throws IOException {
        // if (args.length == 0) {
        //     System.err.println("Usage: java -jar rule-validator.jar <path-to-languagetool-project>");
        //     System.err.println("WARNING: This script will modify files in-place. Please back up your project first.");
        //     return;
        // }

        Path startPath = Paths.get("/Users/saugata/OSS/languagetoolv6.5");
        System.out.println("🔍 Starting scan and auto-fix in: " + startPath.toAbsolutePath());
        
        AtomicInteger filesModified = new AtomicInteger(0);

        try (Stream<Path> stream = Files.walk(startPath)) {
            stream.filter(path -> path.toString().endsWith("grammar.xml"))
                  .forEach(path -> {
                      if (processAndFixFile(path)) {
                          filesModified.incrementAndGet();
                      }
                  });
        }

        System.out.println("\n✅ Scan complete. Modified " + filesModified.get() + " file(s).");
    }

    // Replace the old processAndFixFile method with this new, more powerful version.
private static boolean processAndFixFile(Path xmlFilePath) {
    try {
        String originalContent = new String(Files.readAllBytes(xmlFilePath), StandardCharsets.UTF_8);
        String modifiedContent = originalContent;

        // --- NEW AUTO-FIXING LOGIC ---

        // Loop from 9 down to 1 to prevent replacing '\1' inside '\10' etc.
        for (int i = 9; i >= 1; i--) {
            // The replacement is the valid LanguageTool <match> syntax.
            String replacement = "<match no=\"" + (i - 1) + "\"/>";
            
            // This is a more advanced regex. It finds a back-reference (\i) that is not part of a word.
            // It uses a "positive lookahead" (?=...) to ensure the back-reference is followed by a space,
            // a tag bracket '<', a period, a question mark, or a quote, which are common delimiters.
            // This prevents it from accidentally replacing things inside other attributes or words.
            Pattern pattern = Pattern.compile("\\\\" + i + "(?=[\\s<\\.\\?'])");

            modifiedContent = pattern.matcher(modifiedContent).replaceAll(Matcher.quoteReplacement(replacement));
        }

        // --- ALSO RUN THE OLD FIXES FOR OTHER SPECIFIC CASES ---
        
        // Fix invalid <token regexp="yes">\N</token> tags
        modifiedContent = modifiedContent.replaceAll("(<token regexp=\"yes\">)\\\\(\\d+)(</token>)", "<token>\\$2</token>");
        
        // --- END OF AUTO-FIXING ---

        // If changes were made, write them back to the file
        if (!originalContent.equals(originalContent)) {
            Files.write(xmlFilePath, modifiedContent.getBytes(StandardCharsets.UTF_8));
            System.out.println("   -> MODIFIED: " + xmlFilePath.getFileName());
        }

        // Now, validate the (potentially modified) file for any remaining errors
        SAXParserFactory factory = SAXParserFactory.newInstance();
        SAXParser saxParser = factory.newSAXParser();
        AndroidRuleHandler handler = new AndroidRuleHandler(xmlFilePath.toString());
        saxParser.parse(xmlFilePath.toFile(), handler);
        
        return !originalContent.equals(modifiedContent);

    } catch (Exception e) {
        System.err.println("Could not process file " + xmlFilePath + ": " + e.getMessage());
        return false;
    }
}

    // The AndroidRuleHandler class remains the same for reporting errors that cannot be auto-fixed.
    private static class AndroidRuleHandler extends DefaultHandler {
        // ... (Paste the entire AndroidRuleHandler class from the previous answer here)
        private final String filePath;
        private Locator locator;
        private String currentElement;
        private StringBuilder elementContent = new StringBuilder();

        public AndroidRuleHandler(String filePath) { this.filePath = filePath; }
        @Override public void setDocumentLocator(Locator locator) { this.locator = locator; }
        @Override public void startElement(String uri, String localName, String qName, Attributes attributes) {
            currentElement = qName;
            elementContent.setLength(0);
            checkAttributeForRegex(attributes, "regexp");
            checkAttributeForRegex(attributes, "regexp_match");
            checkAttributeForRegex(attributes, "postag_regexp");
            checkAttributeForRegex(attributes, "chunk_re");
        }
        @Override public void characters(char[] ch, int start, int length) { elementContent.append(ch, start, length); }
        @Override public void endElement(String uri, String localName, String qName) {
            if ("token".equalsIgnoreCase(qName)) {
                String isRegexp = getElementText();
                if (isRegexp.matches("\\\\\\d+")) {
                     reportError("Token contains a back-reference but is not marked as a regex. If this should be a regex, it is invalid. If it's a back-reference to a previous token, remove the 'regexp=\"yes\"' attribute.", isRegexp);
                }
            } else if ("suggestion".equalsIgnoreCase(qName)) {
                String suggestionText = getElementText();
                if (suggestionText.matches("\\\\\\d+")) {
                    reportError("Suggestion uses a regex back-reference '\\" + suggestionText.charAt(1) + "'. Use '<match no=\"" + (Integer.parseInt(suggestionText.substring(1)) - 1) + "\"/>' instead.", suggestionText);
                }
            }
        }
        private void checkAttributeForRegex(Attributes attributes, String attrName) {
            String regex = attributes.getValue(attrName);
            if (regex != null) validateRegexPattern(regex);
        }
        private String getElementText() { return elementContent.toString().trim(); }
        private void validateRegexPattern(String pattern) {
            if (pattern.startsWith("(?U)") || pattern.startsWith("(?u)") || pattern.startsWith("(?i)") || pattern.startsWith("(?)")) {
                reportError("Pattern contains an embedded flag (e.g., (?i)) which is not supported on Android. Rewrite the regex to be flag-less (e.g., use '[hH]' instead of '(?i)h').", pattern);
                return;
            }
            try {
                Pattern.compile(pattern);
            } catch (PatternSyntaxException e) {
                reportError("Invalid regex syntax: " + e.getDescription(), pattern);
            }
        }
        private void reportError(String message, String pattern) {
            System.out.println("--------------------------------------------------");
            System.out.println("❌ ERROR FOUND in " + new java.io.File(filePath).getName());
            System.out.println("   File: " + filePath);
            System.out.println("   Line: " + (locator != null ? locator.getLineNumber() : "N/A"));
            System.out.println("   Message: " + message);
            System.out.println("   Problematic Pattern: '" + pattern + "'");
            System.out.println("--------------------------------------------------\n");
        }
    }
}
