package com.cognitrend.trend;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MlScore(
        @JsonProperty("trend_score") double trendScore,
        @JsonProperty("status") String status,
        @JsonProperty("sessions_used") int sessionsUsed,
        @JsonProperty("model_version") String modelVersion) {}
