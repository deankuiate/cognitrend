package com.cognitrend.trend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Component
public class HttpMlClient implements MlClient {

    private record ScoreRequest(List<SessionPoint> sessions) {}

    private final RestClient http;

    public HttpMlClient(@Value("${ml.base-url}") String baseUrl, @Value("${ml.timeout-ms}") int timeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public MlScore score(List<SessionPoint> sessions) {
        try {
            return http.post().uri("/score").body(new ScoreRequest(sessions)).retrieve().body(MlScore.class);
        } catch (RestClientException e) {
            throw new MlUnavailableException("ML service call failed", e);
        }
    }
}
