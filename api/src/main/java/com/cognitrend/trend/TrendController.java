package com.cognitrend.trend;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/trend")
public class TrendController {

    private final TrendService trends;

    public TrendController(TrendService trends) {
        this.trends = trends;
    }

    @GetMapping
    public TrendResponse trend(@AuthenticationPrincipal String userId) {
        return trends.trendFor(UUID.fromString(userId));
    }
}
