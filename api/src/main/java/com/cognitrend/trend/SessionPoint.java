package com.cognitrend.trend;

import com.fasterxml.jackson.annotation.JsonProperty;

/** One session as the ML service expects it (snake_case JSON). */
public record SessionPoint(
        @JsonProperty("reaction_ms") double reactionMs,
        @JsonProperty("accuracy") double accuracy,
        @JsonProperty("completion_sec") double completionSec,
        @JsonProperty("rt_std") double rtStd) {}
