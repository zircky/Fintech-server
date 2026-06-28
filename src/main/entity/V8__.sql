CREATE TABLE auth_sessions
(
    id         UUID        NOT NULL,
    user_id    UUID        NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT pk_auth_sessions PRIMARY KEY (id)
);

ALTER TABLE auth_sessions
    ADD CONSTRAINT uc_auth_sessions_token_hash UNIQUE (token_hash);