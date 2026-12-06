-- Profil métier des utilisateurs. L'identité et le mot de passe sont gérés par Keycloak.
CREATE TABLE utilisateur (
    id            BIGSERIAL PRIMARY KEY,
    keycloak_id   VARCHAR(64)  NOT NULL UNIQUE,
    nom           VARCHAR(100) NOT NULL,
    prenom        VARCHAR(100) NOT NULL,
    email         VARCHAR(150) NOT NULL UNIQUE,
    telephone     VARCHAR(30),
    role          VARCHAR(30)  NOT NULL,
    statut        VARCHAR(20)  NOT NULL,
    matricule     VARCHAR(50),
    note_moyenne  DOUBLE PRECISION,
    date_creation TIMESTAMP    NOT NULL
);

CREATE INDEX idx_utilisateur_statut ON utilisateur (statut);
