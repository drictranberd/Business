-- Schema initial du service d'authentification.
-- Toute evolution ulterieure passe par un nouveau fichier V2__..., jamais par la modification
-- de celui-ci : les bases deja deployees chez les clients ne rejouent pas les migrations passees.

CREATE TABLE auth_application (
    id                  BIGSERIAL PRIMARY KEY,
    code                VARCHAR(100)  NOT NULL UNIQUE,
    display_name        VARCHAR(255)  NOT NULL,
    front_url           VARCHAR(500)  NOT NULL,
    auth_modes          VARCHAR(100)  NOT NULL DEFAULT 'LOCAL',
    oidc_issuer_url     VARCHAR(500),
    oidc_client_id      VARCHAR(200),
    oidc_client_secret  VARCHAR(500),
    oidc_scopes         VARCHAR(300)  DEFAULT 'openid profile email',
    oidc_redirect_uri   VARCHAR(500),
    oidc_auto_provision BOOLEAN       NOT NULL DEFAULT FALSE,
    service_key_hash    VARCHAR(200)  NOT NULL,
    created_at          TIMESTAMPTZ   NOT NULL,
    updated_at          TIMESTAMPTZ   NOT NULL
);

COMMENT ON COLUMN auth_application.auth_modes IS 'Modes actifs separes par des virgules : LOCAL, OIDC, ou LOCAL,OIDC';
COMMENT ON COLUMN auth_application.service_key_hash IS 'Empreinte BCrypt de la cle partagee avec le back metier';

CREATE TABLE app_user (
    id                   BIGSERIAL PRIMARY KEY,
    application_id       BIGINT        NOT NULL REFERENCES auth_application (id) ON DELETE CASCADE,
    email                VARCHAR(255)  NOT NULL,
    first_name           VARCHAR(255),
    last_name            VARCHAR(255),
    password_hash        VARCHAR(200),
    must_change_password BOOLEAN       NOT NULL DEFAULT FALSE,
    active               BOOLEAN       NOT NULL DEFAULT TRUE,
    last_login_at        TIMESTAMPTZ,
    created_at           TIMESTAMPTZ   NOT NULL,
    updated_at           TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uk_app_user_application_email UNIQUE (application_id, email)
);

COMMENT ON COLUMN app_user.password_hash IS 'Empreinte BCrypt. Vide pour un utilisateur qui ne se connecte que par SSO';

CREATE INDEX idx_app_user_email ON app_user (lower(email));

CREATE TABLE app_user_front_right (
    user_id BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    code    VARCHAR(100) NOT NULL,
    PRIMARY KEY (user_id, code)
);

CREATE TABLE app_user_back_right (
    user_id BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    code    VARCHAR(100) NOT NULL,
    PRIMARY KEY (user_id, code)
);

CREATE TABLE auth_session (
    id                BIGSERIAL PRIMARY KEY,
    token_hash        VARCHAR(64)  NOT NULL UNIQUE,
    user_email        VARCHAR(255) NOT NULL,
    user_first_name   VARCHAR(255),
    user_last_name    VARCHAR(255),
    identity_provider VARCHAR(50)  NOT NULL,
    expires_at        TIMESTAMPTZ  NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    last_access_at    TIMESTAMPTZ  NOT NULL
);

COMMENT ON COLUMN auth_session.token_hash IS 'SHA-256 du jeton. Le jeton en clair n''existe que dans le cookie du navigateur';

CREATE INDEX idx_auth_session_expires_at ON auth_session (expires_at);
CREATE INDEX idx_auth_session_user_email ON auth_session (lower(user_email));
