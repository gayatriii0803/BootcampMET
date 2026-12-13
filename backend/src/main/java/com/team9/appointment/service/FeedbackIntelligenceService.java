package com.team9.appointment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team9.appointment.dto.intelligence.FeedbackIntelligenceDto;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.ProviderReview;
import com.team9.appointment.repository.ProviderReviewRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Feedback intelligence analyzer using real database ProviderReview records.
 * Extracts sentiment, common complaints (wait time, delays, staff, communication),
 * appreciated strengths, provider-wise summaries (no private PII), and monthly trends.
 */
@Service
public class FeedbackIntelligenceService {

    private static final Logger log = LoggerFactory.getLogger(FeedbackIntelligenceService.class);
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final ProviderReviewRepository reviewRepository;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.ai.api-key:}")
    private String aiApiKey = "";

    @Value("${app.ai.api-url:https://api.openai.com/v1/chat/completions}")
    private String aiApiUrl = "https://api.openai.com/v1/chat/completions";

    @Value("${app.ai.model:gpt-4o-mini}")
    private String aiModel = "gpt-4o-mini";

    public FeedbackIntelligenceService(ProviderReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    @Autowired(required = false)
    void configureAiSettings(
            @Value("${app.ai.api-key:}") String aiApiKey,
            @Value("${app.ai.api-url:https://api.openai.com/v1/chat/completions}") String aiApiUrl,
            @Value("${app.ai.model:gpt-4o-mini}") String aiModel
    ) {
        this.aiApiKey = aiApiKey != null ? aiApiKey.trim() : "";
        this.aiApiUrl = aiApiUrl != null ? aiApiUrl.trim() : "https://api.openai.com/v1/chat/completions";
        this.aiModel = aiModel != null ? aiModel.trim() : "gpt-4o-mini";
    }

    @Transactional(readOnly = true)
    public FeedbackIntelligenceDto analyzeFeedback(Long providerId) {
        List<ProviderReview> all = reviewRepository.findAllWithDetails();
        List<ProviderReview> reviews = all.stream()
                .filter(r -> r.getVisible() == null || Boolean.TRUE.equals(r.getVisible()))
                .filter(r -> providerId == null || (r.getProvider() != null && r.getProvider().getId().equals(providerId)))
                .toList();

        FeedbackIntelligenceDto dto = new FeedbackIntelligenceDto();
        int total = reviews.size();
        dto.setTotalReviews(total);

        if (total == 0) {
            dto.setAverageRating(0.0);
            dto.setOverallSentiment("NO_DATA");
            dto.setPositivePercentage(0.0);
            dto.setNegativePercentage(0.0);
            dto.setNeutralPercentage(0.0);
            dto.setCommonComplaints(List.of());
            dto.setMostAppreciatedServices(List.of());
            dto.setProviderSummaries(List.of());
            dto.setMonthlyTrends(List.of());
            dto.setExecutiveSummary("No moderated customer feedback records are available yet.");
            return dto;
        }

        int pos = 0;
        int neg = 0;
        int neu = 0;
        double ratingSum = 0.0;

        Map<String, Integer> complaints = new LinkedHashMap<>();
        Map<String, Integer> strengths = new LinkedHashMap<>();
        Map<String, int[]> monthBuckets = new TreeMap<>();
        Map<Long, List<ProviderReview>> byProvider = new LinkedHashMap<>();

        for (ProviderReview r : reviews) {
            int rating = r.getRating() != null ? r.getRating() : 3;
            ratingSum += rating;
            String comment = r.getComment() != null ? r.getComment().toLowerCase(Locale.ROOT) : "";

            String sentiment = classifySentiment(rating, comment);
            if ("POSITIVE".equals(sentiment)) pos++;
            else if ("NEGATIVE".equals(sentiment)) neg++;
            else neu++;

            // Topic tagging from comment text & rating
            if ("NEGATIVE".equals(sentiment) || rating <= 3) {
                for (String tag : extractComplaintCategories(comment, rating)) {
                    complaints.merge(tag, 1, Integer::sum);
                }
            }
            if ("POSITIVE".equals(sentiment) || rating >= 4) {
                for (String tag : extractStrengthCategories(comment, rating)) {
                    strengths.merge(tag, 1, Integer::sum);
                }
            }

            if (r.getCreatedAt() != null) {
                String m = r.getCreatedAt().format(MONTH_FMT);
                int[] counts = monthBuckets.computeIfAbsent(m, k -> new int[4]);
                counts[0]++;
                if ("POSITIVE".equals(sentiment)) counts[1]++;
                else if ("NEGATIVE".equals(sentiment)) counts[2]++;
                else counts[3]++;
            }

            if (r.getProvider() != null) {
                byProvider.computeIfAbsent(r.getProvider().getId(), k -> new ArrayList<>()).add(r);
            }
        }

        double avgRating = round1(ratingSum / total);
        double posPct = round1((pos * 100.0) / total);
        double negPct = round1((neg * 100.0) / total);
        double neuPct = round1((neu * 100.0) / total);
        String overall = posPct >= 65.0 ? "POSITIVE" : (negPct >= 40.0 ? "NEGATIVE" : "MIXED");

        dto.setAverageRating(avgRating);
        dto.setOverallSentiment(overall);
        dto.setPositivePercentage(posPct);
        dto.setNegativePercentage(negPct);
        dto.setNeutralPercentage(neuPct);
        dto.setCommonComplaints(toTopicList(complaints, total));
        dto.setMostAppreciatedServices(toTopicList(strengths, total));

        // Provider-wise anonymized summaries (no customer emails/phones exposed)
        List<FeedbackIntelligenceDto.ProviderFeedbackSummary> provSummaries = new ArrayList<>();
        for (Map.Entry<Long, List<ProviderReview>> e : byProvider.entrySet()) {
            List<ProviderReview> list = e.getValue();
            Provider prov = list.get(0).getProvider();
            int pPos = 0;
            int pNeg = 0;
            double pSum = 0;
            Map<String, Integer> pStrengths = new LinkedHashMap<>();
            Map<String, Integer> pComplaints = new LinkedHashMap<>();
            for (ProviderReview r : list) {
                int rat = r.getRating() != null ? r.getRating() : 3;
                pSum += rat;
                String c = r.getComment() != null ? r.getComment().toLowerCase(Locale.ROOT) : "";
                String s = classifySentiment(rat, c);
                if ("POSITIVE".equals(s)) {
                    pPos++;
                    extractStrengthCategories(c, rat).forEach(t -> pStrengths.merge(t, 1, Integer::sum));
                } else if ("NEGATIVE".equals(s)) {
                    pNeg++;
                    extractComplaintCategories(c, rat).forEach(t -> pComplaints.merge(t, 1, Integer::sum));
                }
            }
            FeedbackIntelligenceDto.ProviderFeedbackSummary ps = new FeedbackIntelligenceDto.ProviderFeedbackSummary();
            ps.setProviderId(prov.getId());
            ps.setProviderName(prov.getUser() != null ? prov.getUser().getFullName() : "Provider #" + prov.getId());
            ps.setSpecialization(prov.getSpecialization());
            ps.setTotalReviews(list.size());
            ps.setAverageRating(round1(pSum / list.size()));
            ps.setPositivePercentage(round1((pPos * 100.0) / list.size()));
            ps.setNegativePercentage(round1((pNeg * 100.0) / list.size()));
            ps.setTopCompliment(topKeyOrNull(pStrengths));
            ps.setTopComplaint(topKeyOrNull(pComplaints));
            provSummaries.add(ps);
        }
        provSummaries.sort(Comparator.comparingDouble(FeedbackIntelligenceDto.ProviderFeedbackSummary::getAverageRating).reversed());
        dto.setProviderSummaries(provSummaries);

        // Monthly trend timeline
        List<FeedbackIntelligenceDto.MonthlySentimentTrend> trends = monthBuckets.entrySet().stream()
                .map(e -> {
                    int[] c = e.getValue();
                    FeedbackIntelligenceDto.MonthlySentimentTrend t = new FeedbackIntelligenceDto.MonthlySentimentTrend();
                    t.setMonth(e.getKey());
                    t.setTotalReviews(c[0]);
                    t.setPositiveCount(c[1]);
                    t.setNegativeCount(c[2]);
                    t.setNeutralCount(c[3]);
                    t.setPositivePercentage(c[0] > 0 ? round1((c[1] * 100.0) / c[0]) : 0.0);
                    return t;
                })
                .toList();
        dto.setMonthlyTrends(trends);

        String topComp = dto.getCommonComplaints().isEmpty() ? "none flagged" : dto.getCommonComplaints().get(0).getCategory();
        String topGood = dto.getMostAppreciatedServices().isEmpty() ? "general care" : dto.getMostAppreciatedServices().get(0).getCategory();
        String baseSummary = String.format(
                "Analyzed %d verified customer reviews (avg %.1f/5, %.1f%% positive, %.1f%% negative). "
                        + "Top appreciated area: %s. Primary complaint focus: %s.",
                total, avgRating, posPct, negPct, topGood, topComp
        );
        dto.setExecutiveSummary(baseSummary);

        if (aiApiKey != null && !aiApiKey.isBlank()) {
            tryEnrichExecutiveSummary(dto);
        }
        return dto;
    }

    private String classifySentiment(int rating, String comment) {
        boolean hasNeg = comment.contains("delay") || comment.contains("wait") && (comment.contains("long") || comment.contains("slow"))
                || comment.contains("rude") || comment.contains("bad") || comment.contains("poor")
                || comment.contains("terrible") || comment.contains("waste") || comment.contains("late");
        boolean hasPos = comment.contains("great") || comment.contains("excellent") || comment.contains("quick")
                || comment.contains("friendly") || comment.contains("helpful") || comment.contains("smooth")
                || comment.contains("polite") || comment.contains("clean");

        if (rating >= 4 && !hasNeg) return "POSITIVE";
        if (rating <= 2) return "NEGATIVE";
        if (rating == 4 && hasNeg) return "MIXED";
        if (rating == 3) {
            if (hasPos && !hasNeg) return "POSITIVE";
            if (hasNeg && !hasPos) return "NEGATIVE";
            return "NEUTRAL";
        }
        return "POSITIVE";
    }

    private List<String> extractComplaintCategories(String c, int rating) {
        List<String> tags = new ArrayList<>();
        if (c.contains("wait") || c.contains("queue") || c.contains("slow") || c.contains("crowd")) {
            tags.add("Waiting Time");
        }
        if (c.contains("delay") || c.contains("late") || c.contains("behind schedule")) {
            tags.add("Appointment Delays");
        }
        if (c.contains("rude") || c.contains("behaviour") || c.contains("behavior") || c.contains("reception") || c.contains("staff")) {
            tags.add("Staff Behaviour");
        }
        if (c.contains("explain") || c.contains("listen") || c.contains("communication") || c.contains("rush")) {
            tags.add("Provider Communication");
        }
        if (c.contains("quality") || c.contains("treatment") || c.contains("service") || c.contains("diagnos")) {
            tags.add("Service Quality");
        }
        if (tags.isEmpty() && rating <= 2) {
            tags.add("General Service Experience");
        }
        return tags;
    }

    private List<String> extractStrengthCategories(String c, int rating) {
        List<String> tags = new ArrayList<>();
        if (c.contains("explain") || c.contains("listen") || c.contains("communicat") || c.contains("clear")) {
            tags.add("Provider Communication");
        }
        if (c.contains("fast") || c.contains("quick") || c.contains("on time") || c.contains("no wait") || c.contains("smooth")) {
            tags.add("Fast Check-In & Low Wait");
        }
        if (c.contains("polite") || c.contains("friendly") || c.contains("staff") || c.contains("helpful") || c.contains("kind")) {
            tags.add("Friendly Staff Behaviour");
        }
        if (c.contains("great") || c.contains("excellent") || c.contains("care") || c.contains("thorough") || c.contains("quality")) {
            tags.add("Service Quality");
        }
        if (tags.isEmpty() && rating >= 4) {
            tags.add("Overall Care Quality");
        }
        return tags;
    }

    private List<FeedbackIntelligenceDto.TopicInsight> toTopicList(Map<String, Integer> map, int total) {
        return map.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(5)
                .map(e -> {
                    FeedbackIntelligenceDto.TopicInsight ti = new FeedbackIntelligenceDto.TopicInsight();
                    ti.setCategory(e.getKey());
                    ti.setCount(e.getValue());
                    ti.setPercentage(round1((e.getValue() * 100.0) / Math.max(1, total)));
                    return ti;
                })
                .collect(Collectors.toList());
    }

    private String topKeyOrNull(Map<String, Integer> map) {
        return map.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    private void tryEnrichExecutiveSummary(FeedbackIntelligenceDto dto) {
        try {
            String prompt = "Summarize these aggregated clinic feedback statistics in 2 crisp actionable sentences without mentioning personal details: "
                    + dto.getExecutiveSummary();
            Map<String, Object> body = Map.of(
                    "model", aiModel,
                    "temperature", 0.2,
                    "max_tokens", 120,
                    "messages", List.of(Map.of("role", "user", "content", prompt))
            );
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(aiApiUrl))
                    .header("Authorization", "Bearer " + aiApiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                JsonNode root = objectMapper.readTree(res.body());
                String content = root.path("choices").path(0).path("message").path("content").asText("").trim();
                if (!content.isEmpty()) {
                    dto.setExecutiveSummary(content);
                    dto.setAiEnhanced(true);
                }
            }
        } catch (Exception ex) {
            log.debug("Feedback AI summary fallback used: {}", ex.getMessage());
        }
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
