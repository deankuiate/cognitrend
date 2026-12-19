CREATE TABLE users (
    id            UUID PRIMARY KEY,
    username      VARCHAR(32)  NOT NULL UNIQUE,   -- anonymous handle: no email, no real name
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE game_sessions (
    id             UUID PRIMARY KEY,
    user_id        UUID             NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    game_type      VARCHAR(40)      NOT NULL,
    reaction_ms    DOUBLE PRECISION NOT NULL CHECK (reaction_ms > 0),
    accuracy       DOUBLE PRECISION NOT NULL CHECK (accuracy BETWEEN 0 AND 1),
    completion_sec DOUBLE PRECISION NOT NULL CHECK (completion_sec > 0),
    rt_std         DOUBLE PRECISION NOT NULL CHECK (rt_std >= 0),
    played_at      TIMESTAMPTZ      NOT NULL,
    created_at     TIMESTAMPTZ      NOT NULL DEFAULT now()
);

-- every hot query is "latest N sessions for one user"
CREATE INDEX idx_sessions_user_played ON game_sessions (user_id, played_at DESC);
