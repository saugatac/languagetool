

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
        if (args.length == 0) {
            System.err.println("Usage: java -jar rule-validator.jar <path-to-languagetool-project>");
            System.err.println("WARNING: This script will modify files in-place. Please back up your project first.");
            return;
        }

        Path startPath = Paths.get(args[0]);
        System.out.println("🔍 Starting scan and auto-fix in: " + startPath.toAbsolutePath());
        
        AtomicInteger filesModified = new AtomicInteger(0);

        try (Stream<Path> stream = Files.walk(startPath)) {
            stream.filter(path -> path.toString().endsWith("grammar.xml") || path.toString().endsWith("style.xml"))
                  .forEach(path -> {
                      if (processAndFixFile(path)) {
                          filesModified.incrementAndGet();
                      }
                  });
        }

        System.out.println("\n✅ Scan complete. Modified " + filesModified.get() + " file(s).");
    }

    private static boolean processAndFixFile(Path xmlFilePath) {
        try {
            String originalContent = new String(Files.readAllBytes(xmlFilePath), StandardCharsets.UTF_8);
            String modifiedContent = originalContent;

            // --- Stage 1: Auto-fix regex flags in attributes (safe) ---
            modifiedContent = fixRegexFlags(modifiedContent, xmlFilePath);
            
            // --- Stage 2: Auto-fix back-references inside tag content (safer method) ---
            modifiedContent = fixBackReferences(modifiedContent);

            // --- Stage 3: Auto-fix invalid <token regexp="yes">\N</token> tags (safe) ---
            modifiedContent = modifiedContent.replaceAll("(<token regexp=\"yes\">)\\\\(\\d+)(</token>)", "<token>\\$2</token>");

            // --- Write changes and do final validation ---
            if (!originalContent.equals(modifiedContent)) {
                Files.write(xmlFilePath, modifiedContent.getBytes(StandardCharsets.UTF_8));
                System.out.println("   -> MODIFIED: " + xmlFilePath.getFileName());
            }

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

    private static String fixRegexFlags(String content, Path xmlFilePath) {
        Pattern attributePattern = Pattern.compile("(regexp(?:_match)?=\")(\\(\\?[iu-]+\\))([^\"]*)(\")");
        Matcher matcher = attributePattern.matcher(content);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String attributeName = matcher.group(1);
            String flag = matcher.group(2);
            String pattern = matcher.group(3);
            String closingQuote = matcher.group(4);

            if (flag.contains("i") && pattern.matches("[a-zA-Z\\-]+")) {
                String replacementPattern = toCaseInsensitiveRegex(pattern);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(attributeName + replacementPattern + closingQuote));
                System.out.println("   [AUTO-FIXED] " + xmlFilePath.getFileName() + ": Converted '" + flag + pattern + "' to '" + replacementPattern + "'");
            } else {
                System.out.println("--------------------------------------------------");
                System.out.println("❌ ERROR: Manual fix needed in " + xmlFilePath.getFileName());
                System.out.println("   File: " + xmlFilePath);
                System.out.println("   Message: Complex regex with unsupported flag '" + flag + "'.");
                System.out.println("   Pattern: '" + pattern + "'");
                System.out.println("--------------------------------------------------\n");
                matcher.appendReplacement(sb, matcher.group(0));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String fixBackReferences(String content) {
        Pattern tagContentPattern = Pattern.compile("(<(?:suggestion|message)[^>]*?>)(.*?)(</(?:suggestion|message)>)", Pattern.DOTALL);
        Matcher tagContentMatcher = tagContentPattern.matcher(content);
        StringBuffer sb = new StringBuffer();
        while (tagContentMatcher.find()) {
            String openingTag = tagContentMatcher.group(1);
            String innerContent = tagContentMatcher.group(2);
            String closingTag = tagContentMatcher.group(3);
            String originalInnerContent = innerContent;

            for (int i = 9; i >= 1; i--) {
                String replacement = "<match no=\"" + i + "\"/>";
                Pattern backrefPattern = Pattern.compile("\\\\" + i + "(?![0-9])"); // Match \N but not \N0 (e.g. \1 vs \10)
                innerContent = backrefPattern.matcher(innerContent).replaceAll(Matcher.quoteReplacement(replacement));
            }
            
            // Use quoteReplacement to avoid "Illegal group reference" if content contains '$'
            tagContentMatcher.appendReplacement(sb, 
                Matcher.quoteReplacement(openingTag) + 
                Matcher.quoteReplacement(innerContent) + 
                Matcher.quoteReplacement(closingTag));
        }
        tagContentMatcher.appendTail(sb);
        return sb.toString();
    }

    private static String toCaseInsensitiveRegex(String pattern) {
        StringBuilder sb = new StringBuilder();
        for (char c : pattern.toCharArray()) {
            if (Character.isLetter(c)) {
                sb.append("[").append(Character.toLowerCase(c)).append(Character.toUpperCase(c)).append("]");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // This handler is now ONLY for reporting errors the auto-fixer cannot handle.
    private static class AndroidRuleHandler extends DefaultHandler {
         private final String filePath;
        private Locator locator;
        public AndroidRuleHandler(String filePath) { this.filePath = filePath; }
        @Override public void setDocumentLocator(Locator locator) { this.locator = locator; }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            checkAttributeForRegex(attributes, "regexp");
            checkAttributeForRegex(attributes, "regexp_match");
        }

        private void checkAttributeForRegex(Attributes attributes, String attrName) {
            String regex = attributes.getValue(attrName);
            if (regex != null) {
                try {
                    Pattern.compile(regex);
                } catch (PatternSyntaxException e) {
                     reportError("Invalid regex syntax after auto-fixing: " + e.getDescription(), regex);
                }
            }
        }
        private void reportError(String message, String pattern) {
            System.out.println("--------------------------------------------------");
            System.out.println("❌ FINAL VALIDATION ERROR in " + new java.io.File(filePath).getName());
            System.out.println("   File: " + filePath);
            System.out.println("   Line: " + (locator != null ? locator.getLineNumber() : "N/A"));
            System.out.println("   Message: " + message);
            System.out.println("   Problematic Pattern: '" + pattern + "'");
            System.out.println("--------------------------------------------------\n");
        }
    }
}