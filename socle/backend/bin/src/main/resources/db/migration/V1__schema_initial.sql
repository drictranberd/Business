-- Schema initial de l'application metier.
-- Table d'exemple : la remplacer par le domaine reel.
-- Les colonnes de tracabilite sont communes a toutes les entites heritant de BaseEntity.

CREATE TABLE client (
    id         BIGSERIAL PRIMARY KEY,
    version    BIGINT       NOT NULL DEFAULT 0,
    nom        VARCHAR(200) NOT NULL,
    email      VARCHAR(255),
    telephone  VARCHAR(30),
    adresse    VARCHAR(500),
    actif      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL,
    created_by VARCHAR(255),
    updated_at TIMESTAMPTZ  NOT NULL,
    updated_by VARCHAR(255)
);

CREATE INDEX idx_client_nom ON client (lower(nom));
