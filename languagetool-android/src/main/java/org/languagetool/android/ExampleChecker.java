package org.languagetool.android;package org.languagetool.android;



import org.languagetool.JLanguageTool;import org.languagetool.JLanguageTool;

import org.languagetool.language.AmericanEnglish;import org.languagetool.language.AmericanEnglish;

import org.languagetool.rules.Rule;import org.languagetool.rules.Rule;

import org.languagetool.rules.RuleMatch;import org.languagetool.rules.RuleMatch;



import java.io.IOException;import java.io.IOException;

import java.util.List;import java.util.List;



public class ExampleChecker {public class ExampleChecker {

  public static void main(String[] args) throws IOException {  public static void main(String[] args) throws IOException {

    String[] sentences = new String[] {    String[] sentences = new String[] {

      "A apple a day keep the doctor away.",      "A apple a day keep the doctor away.",

      "She go to school yesterday.",      "She go to school yesterday.",

      // check("She goes to market yesterday.");      // check("She goes to market yesterday.");

      "I have a umbrella.",      "I have a umbrella.",

      "She go to market yesterday.",        "She go to market yesterday.",  

      "He don't likes mangoes.",        "He don't likes mangoes.",  

      "They is playing football in the park.",        "They is playing football in the park.",  

      "I am agree with you.",        "I am agree with you.",  

      "Does she goes to school daily?",        "Does she goes to school daily?",  

      "We was very tired after the trip.",        "We was very tired after the trip.",  

      "The informations are not correct.",        "The informations are not correct.",  

      // check("He is senior from me.");        // check("He is senior from me.");  

      "Me and him are good friends.",        "Me and him are good friends.",  

      "She did not went to the party.",        "She did not went to the party.",  

      "There is many reasons for this problem.",        "There is many reasons for this problem.",  

      "He speak English very good.",        "He speak English very good.",  

      "The teacher explained me the lesson.",        "The teacher explained me the lesson.",  

      // check("Neither of the boys have done their homework.");        // check("Neither of the boys have done their homework.");  

      "Each of the players are wearing new shoes.",        "Each of the players are wearing new shoes.",  

      "He is married with a doctor.",        "He is married with a doctor.",  

      // check("She suggested me to go there.");        // check("She suggested me to go there.");  

      "You must return back the book tomorrow.",      "You must return back the book tomorrow.",  

      "I look forward to meet you."      "I look forward to meet you."

      // check("The news are very shocking today.");        // check("The news are very shocking today.");  

    };    };

    JLanguageTool lt = new JLanguageTool(new AmericanEnglish());    JLanguageTool lt = new JLanguageTool(new AmericanEnglish());

    // disable remote/AI rules to keep this example offline    // disable remote/AI rules to keep this example offline

    for (Rule rule : lt.getAllRules()) {    for (Rule rule : lt.getAllRules()) {

      String id = rule.getId();      String id = rule.getId();

      if (id != null && (id.startsWith("REMOTE_") || id.contains("REMOTE") || id.contains("AI_"))) {      if (id != null && (id.startsWith("REMOTE_") || id.contains("REMOTE") || id.contains("AI_"))) {

        lt.disableRule(id);        lt.disableRule(id);

      }      }

    }    }

    for (String s : sentences) {    for (String s : sentences) {

      List<RuleMatch> matches = lt.check(s);      List<RuleMatch> matches = lt.check(s);

      System.out.println("Sentence: " + s);      System.out.println("Sentence: " + s);

      System.out.println("Matches: " + matches);      System.out.println("Matches: " + matches);

    }    }

  }  }

}}

