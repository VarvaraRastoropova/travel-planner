CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE TABLE access_tokens (
    token_hash CHAR(64) PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX access_tokens_expiration_idx ON access_tokens(expires_at);
ALTER TABLE trips ADD COLUMN user_id UUID REFERENCES users(id);
CREATE INDEX trips_user_id_idx ON trips(user_id);
ALTER TABLE routes ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
CREATE TABLE generation_jobs (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id),
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    text VARCHAR(2000) NOT NULL,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    route_id UUID REFERENCES routes(id) ON DELETE SET NULL,
    error VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);
CREATE INDEX generation_jobs_pending_idx ON generation_jobs(status, published_at);
CREATE INDEX generation_jobs_user_idx ON generation_jobs(user_id);
