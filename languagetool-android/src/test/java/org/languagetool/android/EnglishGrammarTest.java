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
        check("I am going school");
        check("She go to school yesterday.");
        check("She goes to market yesterday.");  
        check("He don't likes mangoes.");  
        check("They is playing football in the park.");  
        check("I am agree with you.");  
        check("Does she goes to school daily?");  
        check("We was very tired after the trip.");  
        check("The informations are not correct.");  
        check("He is senior than me.");  
        check("Me and him are good friends.");  
        check("She did not went to the party.");  
        check("There is many reasons for this problem.");  
        check("He speak English very good.");  
        check("The teacher explained me the lesson.");  
        check("Neither of the boys have done their homework.");  
        check("Each of the players are wearing new shoes.");  
        check("He is married with a doctor.");  
        check("She suggested me to go there.");  
        check("You must return back the book tomorrow.");  
        check("I look forward to meet you.");  
        check("The news are very shocking today.");  

    }
    public static void main(String[] args) {
        EnglishGrammarTest test = new EnglishGrammarTest();
        try {
            test.testSimpleGrammar();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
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
        // assertTrue("Expected at least one grammar or agreement issue", matches.size() > 0);
    }
}