package com.cognitrend.trend;

public record TrendResponse(String status, Double trendScore, int sessionsUsed, String modelVersion, String message) {
    public static final String DISCLAIMER = "Trend indicator only. This is not a diagnosis.";
}
