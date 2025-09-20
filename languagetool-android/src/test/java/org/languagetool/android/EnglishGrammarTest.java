package org.languagetool.android;

import org.junit.Test;
import org.languagetool.JLanguageTool;
import org.languagetool.language.AmericanEnglish;
import org.languagetool.rules.Rule;
import org.languagetool.rules.RuleMatch;

import java.io.IOException;
import java.util.List;

import static org.junit.Assert.assertTrue;

public class EnglishGrammarTest {

    @Test
    public void testSimpleGrammar() throws IOException {
        check("A apple a day keep the doctor away.");
        check("She go to school yesterday.");
    }
    private void check(String sentence) throws IOException{
        JLanguageTool lt = new JLanguageTool(new AmericanEnglish());
        for (Rule rule : lt.getAllRules()) {
            String id = rule.getId();
            if (id != null && (id.startsWith("REMOTE_") || id.contains("REMOTE") || id.contains("AI_"))) {
                lt.disableRule(id);
            }
        }
        List<RuleMatch> matches = lt.check(sentence);
        System.out.println("Checking sentence: " + sentence);
        System.out.println("matches = " + matches);
        assertTrue("Expected at least one grammar or agreement issue", matches.size() > 0);
    }
}
