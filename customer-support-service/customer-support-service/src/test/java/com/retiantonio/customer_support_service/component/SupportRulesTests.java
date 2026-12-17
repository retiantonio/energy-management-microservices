package com.retiantonio.customer_support_service.component;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SupportRulesTests {

    private final SupportRules rules = new SupportRules();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Can I talk to a real person?            | human",
            "I forgot my password                    | password",
            "How do I sign up?                       | register",
            "Please delete my account                | delete-account",
            "Can you add a device for me?            | add-device",
            "Where are my devices                    | devices",
            "How can I see my consumption?           | consumption",
            "Why did I get an overconsumption alert? | overconsumption",
            "How often does the simulator send data? | simulator",
            "The chart shows the wrong hour          | consumption",
            "Which time zone is used?                | timezone",
            "How much is my bill?                    | price",
            "Hello!                                  | greeting",
            "Thank you                               | thanks",
            "Bye                                     | bye",
            "Bună ziua, salut                        | greeting"
    })
    void answersCommonQuestions(String message, String expectedRule) {
        assertEquals(expectedRule, rules.match(message).orElseThrow().name());
    }

    @Test
    void hasAtLeastTenRules() {
        assertTrue(rules.rules().size() >= 10);
    }

    @Test
    void matchesWholeWordsOnly() {
        assertTrue(rules.match("this is something else").isEmpty(), "'hi' must not match inside 'this'");
    }

    @Test
    void noRuleForUnknownQuestions() {
        assertTrue(rules.match("Why is the sky blue?").isEmpty());
    }
}
