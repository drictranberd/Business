-- Modules, droits par module, et apparence servie par le serveur.
--
-- Un module correspond a une application sur mesure deployee chez le client. Il est
-- toujours declare par le code du back metier concerne, jamais saisi a la main : les
-- codes de droits doivent correspondre aux @PreAuthorize, sans quoi ils ne protegent rien.
-- L'administration ne fait qu'attribuer ce que le code a declare.

-- --- Apparence de l'application ---------------------------------------------------
ALTER TABLE auth_application ADD COLUMN subtitle           VARCHAR(300);
ALTER TABLE auth_application ADD COLUMN logo               TEXT;
ALTER TABLE auth_application ADD COLUMN accent_color       VARCHAR(20)  NOT NULL DEFAULT '#4f6ef7';
ALTER TABLE auth_application ADD COLUMN accent_hover_color VARCHAR(20)  NOT NULL DEFAULT '#3b5ae0';
ALTER TABLE auth_application ADD COLUMN accent_light_color VARCHAR(20)  NOT NULL DEFAULT '#eef1fe';
ALTER TABLE auth_application ADD COLUMN default_route      VARCHAR(200) NOT NULL DEFAULT '/';

COMMENT ON COLUMN auth_application.logo IS 'URL ou image encodee en donnees. Vide : la premiere lettre du nom est utilisee';

-- --- Modules -----------------------------------------------------------------------
CREATE TABLE app_module (
    id             BIGSERIAL PRIMARY KEY,
    application_id BIGINT       NOT NULL REFERENCES auth_application (id) ON DELETE CASCADE,
    code           VARCHAR(100) NOT NULL,
    libelle        VARCHAR(200) NOT NULL,
    icone          TEXT,
    route          VARCHAR(200),
    position       INTEGER      NOT NULL DEFAULT 100,
    -- Un module systeme est fourni par le socle et non par un back metier : il n'est
    -- jamais retire par une synchronisation.
    systeme        BOOLEAN      NOT NULL DEFAULT FALSE,
    actif          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_app_module_application_code UNIQUE (application_id, code)
);

-- --- Droits declares par un module -------------------------------------------------
CREATE TABLE module_right (
    id         BIGSERIAL PRIMARY KEY,
    module_id  BIGINT       NOT NULL REFERENCES app_module (id) ON DELETE CASCADE,
    code       VARCHAR(100) NOT NULL,
    libelle    VARCHAR(200) NOT NULL,
    -- FRONT : affiche ou masque un ecran. BACK : expose en authority RIGHT_*, protege
    -- reellement les operations.
    portee     VARCHAR(10)  NOT NULL,
    -- Un droit retire du code est desactive plutot que supprime : les attributions
    -- survivent a un retrait temporaire, et reprennent effet si le droit revient.
    actif      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_module_right_module_code UNIQUE (module_id, code),
    CONSTRAINT ck_module_right_portee CHECK (portee IN ('FRONT', 'BACK'))
);

-- --- Attribution d'un droit a un utilisateur ---------------------------------------
CREATE TABLE app_user_module_right (
    user_id         BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    module_right_id BIGINT NOT NULL REFERENCES module_right (id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, module_right_id)
);

CREATE INDEX idx_module_right_module ON module_right (module_id);
CREATE INDEX idx_app_user_module_right_user ON app_user_module_right (user_id);

-- --- Module systeme d'administration -----------------------------------------------
-- Fourni par le socle, present dans toute application. Ses droits ne dependent d'aucun
-- back metier : ils gouvernent l'ecran d'administration lui-meme.
INSERT INTO app_module (application_id, code, libelle, route, position, systeme, icone)
SELECT id, 'administration', 'Administration', '/administration', 900, TRUE,
       '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.6a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>'
FROM auth_application;

INSERT INTO module_right (module_id, code, libelle, portee)
SELECT m.id, d.code, d.libelle, d.portee
FROM app_module m
CROSS JOIN (VALUES
    ('ADMIN',            'Administrer l''application', 'BACK'),
    ('USERS_READ',       'Consulter les utilisateurs', 'FRONT'),
    ('USERS_WRITE',      'Gerer les utilisateurs',     'BACK'),
    ('SETTINGS_WRITE',   'Modifier les parametres',    'BACK')
) AS d(code, libelle, portee)
WHERE m.code = 'administration';

-- --- Reprise des droits existants ---------------------------------------------------
-- Les droits etaient jusqu'ici de simples chaines sans rattachement. Ceux qui
-- correspondent au module d'administration sont repris ; les autres, issus de code
-- metier, seront recrees par la premiere synchronisation du back concerne.
INSERT INTO app_user_module_right (user_id, module_right_id)
SELECT DISTINCT u.id, r.id
FROM app_user u
JOIN app_module m ON m.application_id = u.application_id AND m.code = 'administration'
JOIN module_right r ON r.module_id = m.id
WHERE EXISTS (SELECT 1 FROM app_user_front_right f WHERE f.user_id = u.id AND f.code = r.code)
   OR EXISTS (SELECT 1 FROM app_user_back_right b WHERE b.user_id = u.id AND b.code = r.code);

DROP TABLE app_user_front_right;
DROP TABLE app_user_back_right;
