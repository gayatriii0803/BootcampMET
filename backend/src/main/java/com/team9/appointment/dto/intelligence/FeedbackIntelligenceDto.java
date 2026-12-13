package com.team9.appointment.dto.intelligence;

import java.util.List;

public class FeedbackIntelligenceDto {

    private int totalReviews;
    private double averageRating;
    private String overallSentiment; // POSITIVE | MIXED | NEGATIVE | NO_DATA
    private double positivePercentage;
    private double negativePercentage;
    private double neutralPercentage;
    private boolean aiEnhanced;
    private String executiveSummary;
    private List<TopicInsight> commonComplaints;
    private List<TopicInsight> mostAppreciatedServices;
    private List<ProviderFeedbackSummary> providerSummaries;
    private List<MonthlySentimentTrend> monthlyTrends;

    public static class TopicInsight {
        private String category;
        private int count;
        private double percentage;

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public int getCount() {
            return count;
        }

        public void setCount(int count) {
            this.count = count;
        }

        public double getPercentage() {
            return percentage;
        }

        public void setPercentage(double percentage) {
            this.percentage = percentage;
        }
    }

    public static class ProviderFeedbackSummary {
        private Long providerId;
        private String providerName;
        private String specialization;
        private int totalReviews;
        private double averageRating;
        private double positivePercentage;
        private double negativePercentage;
        private String topCompliment;
        private String topComplaint;

        public Long getProviderId() {
            return providerId;
        }

        public void setProviderId(Long providerId) {
            this.providerId = providerId;
        }

        public String getProviderName() {
            return providerName;
        }

        public void setProviderName(String providerName) {
            this.providerName = providerName;
        }

        public String getSpecialization() {
            return specialization;
        }

        public void setSpecialization(String specialization) {
            this.specialization = specialization;
        }

        public int getTotalReviews() {
            return totalReviews;
        }

        public void setTotalReviews(int totalReviews) {
            this.totalReviews = totalReviews;
        }

        public double getAverageRating() {
            return averageRating;
        }

        public void setAverageRating(double averageRating) {
            this.averageRating = averageRating;
        }

        public double getPositivePercentage() {
            return positivePercentage;
        }

        public void setPositivePercentage(double positivePercentage) {
            this.positivePercentage = positivePercentage;
        }

        public double getNegativePercentage() {
            return negativePercentage;
        }

        public void setNegativePercentage(double negativePercentage) {
            this.negativePercentage = negativePercentage;
        }

        public String getTopCompliment() {
            return topCompliment;
        }

        public void setTopCompliment(String topCompliment) {
            this.topCompliment = topCompliment;
        }

        public String getTopComplaint() {
            return topComplaint;
        }

        public void setTopComplaint(String topComplaint) {
            this.topComplaint = topComplaint;
        }
    }

    public static class MonthlySentimentTrend {
        private String month; // YYYY-MM
        private int totalReviews;
        private int positiveCount;
        private int negativeCount;
        private int neutralCount;
        private double positivePercentage;

        public String getMonth() {
            return month;
        }

        public void setMonth(String month) {
            this.month = month;
        }

        public int getTotalReviews() {
            return totalReviews;
        }

        public void setTotalReviews(int totalReviews) {
            this.totalReviews = totalReviews;
        }

        public int getPositiveCount() {
            return positiveCount;
        }

        public void setPositiveCount(int positiveCount) {
            this.positiveCount = positiveCount;
        }

        public int getNegativeCount() {
            return negativeCount;
        }

        public void setNegativeCount(int negativeCount) {
            this.negativeCount = negativeCount;
        }

        public int getNeutralCount() {
            return neutralCount;
        }

        public void setNeutralCount(int neutralCount) {
            this.neutralCount = neutralCount;
        }

        public double getPositivePercentage() {
            return positivePercentage;
        }

        public void setPositivePercentage(double positivePercentage) {
            this.positivePercentage = positivePercentage;
        }
    }

    public int getTotalReviews() {
        return totalReviews;
    }

    public void setTotalReviews(int totalReviews) {
        this.totalReviews = totalReviews;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    public String getOverallSentiment() {
        return overallSentiment;
    }

    public void setOverallSentiment(String overallSentiment) {
        this.overallSentiment = overallSentiment;
    }

    public double getPositivePercentage() {
        return positivePercentage;
    }

    public void setPositivePercentage(double positivePercentage) {
        this.positivePercentage = positivePercentage;
    }

    public double getNegativePercentage() {
        return negativePercentage;
    }

    public void setNegativePercentage(double negativePercentage) {
        this.negativePercentage = negativePercentage;
    }

    public double getNeutralPercentage() {
        return neutralPercentage;
    }

    public void setNeutralPercentage(double neutralPercentage) {
        this.neutralPercentage = neutralPercentage;
    }

    public boolean isAiEnhanced() {
        return aiEnhanced;
    }

    public void setAiEnhanced(boolean aiEnhanced) {
        this.aiEnhanced = aiEnhanced;
    }

    public String getExecutiveSummary() {
        return executiveSummary;
    }

    public void setExecutiveSummary(String executiveSummary) {
        this.executiveSummary = executiveSummary;
    }

    public List<TopicInsight> getCommonComplaints() {
        return commonComplaints;
    }

    public void setCommonComplaints(List<TopicInsight> commonComplaints) {
        this.commonComplaints = commonComplaints;
    }

    public List<TopicInsight> getMostAppreciatedServices() {
        return mostAppreciatedServices;
    }

    public void setMostAppreciatedServices(List<TopicInsight> mostAppreciatedServices) {
        this.mostAppreciatedServices = mostAppreciatedServices;
    }

    public List<ProviderFeedbackSummary> getProviderSummaries() {
        return providerSummaries;
    }

    public void setProviderSummaries(List<ProviderFeedbackSummary> providerSummaries) {
        this.providerSummaries = providerSummaries;
    }

    public List<MonthlySentimentTrend> getMonthlyTrends() {
        return monthlyTrends;
    }

    public void setMonthlyTrends(List<MonthlySentimentTrend> monthlyTrends) {
        this.monthlyTrends = monthlyTrends;
    }
}
