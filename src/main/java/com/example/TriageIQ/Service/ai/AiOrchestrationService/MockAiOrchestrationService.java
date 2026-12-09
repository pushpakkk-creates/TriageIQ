package com.example.TriageIQ.Service.ai.AiOrchestrationService;

import com.example.TriageIQ.Service.ai.model.AiDecision;
import com.example.TriageIQ.Service.ai.model.ReplySuggestionResult;
import com.example.TriageIQ.Service.ai.model.TicketClassificationResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock", matchIfMissing = true)
public class MockAiOrchestrationService implements AiOrchestrationService{
    private static final Map<String, Set<String>> CATEGORY_SIGNALS = Map.of(
            "finance", Set.of("finance", "financial", "payment", "billing", "bill", "money", "transaction", "refund", "charge", "charged", "invoice", "card", "bank", "deduct", "deducted", "transfer"),
            "account", Set.of("account", "login", "log", "signin", "sign", "access", "password", "blocked", "block", "credential", "authentication", "auth", "locked", "lock", "recover", "recovery"),
            "technical", Set.of("technical", "bug", "error", "crash", "app", "website", "system", "software", "broken", "loading", "slow"),
            "delivery", Set.of("delivery", "shipping", "ship", "order", "package", "tracking", "parcel", "purchase"),
            "subscription", Set.of("subscription", "plan", "renewal", "renew", "cancel", "cancellation", "membership")
    );
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "for", "from", "i", "in", "is", "it", "my", "of", "on", "or", "the", "to", "was", "with", "issue", "problem", "help"
    );
    private static final Set<String> STRONG_FINANCE_SIGNALS = Set.of(
            "money", "payment", "billing", "refund", "transaction", "deduct", "deducted", "charge", "charged", "invoice", "bank", "card"
    );

    @Override
    public AiDecision<TicketClassificationResult> classifyTicket(
            String subject, String description, List<String> availableCategoryNames) {

        if (availableCategoryNames.isEmpty()) {
            return AiDecision.failure("No active categories available to classify into");
        }

        Set<String> ticketTokens = tokens(subject + " " + description);
        List<CategoryScore> ranked = availableCategoryNames.stream()
                .map(name -> new CategoryScore(name, score(name, ticketTokens)))
                .sorted((left, right) -> Integer.compare(right.score(), left.score()))
                .toList();

        CategoryScore best = ranked.get(0);
        int secondScore = ranked.size() > 1 ? ranked.get(1).score() : 0;
        boolean hasClearMatch = best.score() > 0 && best.score() > secondScore;
        String category = best.score() > 0
                ? best.name()
                : availableCategoryNames.stream()
                        .filter(name -> tokens(name).contains("general"))
                        .findFirst()
                        .orElse(best.name());
        double confidence = hasClearMatch ? Math.min(0.95, 0.70 + Math.min(best.score(), 5) * 0.05) : 0.4;
        String priority = priority(ticketTokens);
        String reasoning = hasClearMatch
                ? "Matched ticket keywords to the " + category + " category."
                : "No unique category matched the ticket keywords; manual review is recommended.";

        return AiDecision.ok(TicketClassificationResult.builder()
                .categoryName(category)
                .suggestedPriority(priority)
                .confidenceScore(confidence)
                .reasoning("Mock keyword classification: " + reasoning)
                .rawResponse("{\"mock\":true,\"matched\":\"" + category + "\"}")
                .build());
    }

    private int score(String categoryName, Set<String> ticketTokens) {
        Set<String> categoryTokens = tokens(categoryName);
        int directHits = (int) categoryTokens.stream().filter(ticketTokens::contains).count();
        int signalHits = CATEGORY_SIGNALS.values().stream()
                .filter(signals -> categoryTokens.stream().anyMatch(signals::contains))
                .mapToInt(signals -> (int) ticketTokens.stream().filter(signals::contains).distinct().count())
                .sum();
        boolean financeCategory = categoryTokens.stream().anyMatch(CATEGORY_SIGNALS.get("finance")::contains);
        int strongFinanceHits = financeCategory
                ? (int) ticketTokens.stream().filter(STRONG_FINANCE_SIGNALS::contains).count()
                : 0;
        return directHits * 3 + signalHits * 2 + strongFinanceHits * 2;
    }

    private Set<String> tokens(String value) {
        if (value == null || value.isBlank()) return Set.of();
        return Arrays.stream(value.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim().split("\\s+"))
                .filter(token -> !token.isBlank() && !STOP_WORDS.contains(token))
                .collect(Collectors.toCollection(HashSet::new));
    }

    private String priority(Set<String> ticketTokens) {
        if (ticketTokens.contains("urgent") || ticketTokens.contains("fraud") || ticketTokens.contains("stolen")) {
            return "URGENT";
        }
        if (Set.of("unauthorized", "deducted", "charged", "blocked", "locked", "unable")
                .stream().anyMatch(ticketTokens::contains)) {
            return "HIGH";
        }
        return "MEDIUM";
    }

    private record CategoryScore(String name, int score) {}

    @Override
    public AiDecision<ReplySuggestionResult> suggestReply(
            String ticketSubject, List<String> conversationHistory, String latestCustomerMessage) {

        return AiDecision.ok(ReplySuggestionResult.builder()
                .suggestedText("Thanks for reaching out about \"" + ticketSubject
                        + "\". A member of our team will follow up shortly with more details.")
                .rawResponse("{\"mock\": true}")
                .build());
    }
}
