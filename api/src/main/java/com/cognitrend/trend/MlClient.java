package com.cognitrend.trend;

import java.util.List;

/** Port to the Python scoring service. An interface so tests can mock it. */
public interface MlClient {
    MlScore score(List<SessionPoint> sessions);
}
