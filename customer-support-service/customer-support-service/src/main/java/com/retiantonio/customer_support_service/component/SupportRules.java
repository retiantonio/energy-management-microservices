package com.retiantonio.customer_support_service.component;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Optional;

/**
 * Rule-based customer support: the first rule with a keyword found in the message answers it.
 * Keywords match whole words, so "hi" does not match "this".
 */
@Component
public class SupportRules {

    public record Rule(String name, List<String> keywords, String answer, boolean forwardToAdmin) {}

    private static final List<Rule> RULES = List.of(
            new Rule("human", List.of("human", "real person", "operator", "talk to admin", "talk to an admin",
                    "administrator", "agent"),
                    "Sure, I forwarded your message to an administrator. They will answer you here.", true),
            new Rule("password", List.of("password", "forgot", "reset", "parola"),
                    "Passwords can only be changed by an administrator. Write \"talk to admin\" and an administrator will reset it for you.", false),
            new Rule("register", List.of("register", "sign up", "signup", "create account", "new account"),
                    "To create an account, open the login page and choose Register. New accounts are client accounts.", false),
            new Rule("delete-account", List.of("delete account", "delete my account", "remove account", "close account"),
                    "Only an administrator can delete an account. Write \"talk to admin\" and tell them which account.", false),
            new Rule("add-device", List.of("add device", "add a device", "new device", "assign", "register device"),
                    "Devices are added and assigned to clients by administrators. Ask an administrator if a device is missing.", false),
            new Rule("devices", List.of("device", "devices", "meter", "my devices"),
                    "Open Devices in the menu to see the devices assigned to your account, with their maximum hourly consumption.", false),
            new Rule("consumption", List.of("consumption", "chart", "history", "kwh", "usage", "graph"),
                    "Open Consumption in the menu, choose a device and a day in the calendar. The chart shows the energy used in every hour of that day.", false),
            new Rule("overconsumption", List.of("alert", "alerts", "notification", "notifications", "overconsumption",
                    "limit", "exceeded", "warning"),
                    "You get a live alert when a device uses more energy in one hour than its maximum hourly consumption. Keep the app open to see alerts.", false),
            new Rule("simulator", List.of("simulator", "smart meter", "reading", "readings", "measurement", "measurements"),
                    "Smart meters send one reading every 10 minutes. The hourly totals are updated as soon as a reading arrives.", false),
            new Rule("timezone", List.of("time zone", "timezone", "wrong hour", "hours are wrong"),
                    "The consumption chart uses your browser's time zone, so the hours match your local clock.", false),
            new Rule("price", List.of("price", "bill", "invoice", "cost", "pay", "payment"),
                    "This system shows energy consumption only. For bills and payments please contact your energy provider.", false),
            new Rule("greeting", List.of("hello", "hi", "hey", "good morning", "good evening", "buna", "salut"),
                    "Hello! I'm the support assistant. Ask me about devices, consumption, alerts or your account, or write \"talk to admin\".", false),
            new Rule("thanks", List.of("thanks", "thank you", "thx", "mersi", "multumesc"),
                    "You're welcome! Anything else I can help with?", false),
            new Rule("bye", List.of("bye", "goodbye", "see you", "pa"),
                    "Goodbye! Write here any time you need help.", false));

    public Optional<Rule> match(String message) {
        String text = normalize(message);
        return RULES.stream()
                .filter(rule -> rule.keywords().stream().anyMatch(keyword -> text.contains(" " + keyword + " ")))
                .findFirst();
    }

    public List<Rule> rules() {
        return RULES;
    }

    private static String normalize(String message) {
        String plain = Normalizer.normalize(message, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return " " + plain.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim() + " ";
    }
}
