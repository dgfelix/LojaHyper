-- V10: Tabelas de auditoria do Hibernate Envers (RNF08).
-- Criadas manualmente para coexistir com Flyway (ddl-auto=none).

-- Sequence usada pelo Envers para gerar o id da revisao (Postgres)
CREATE SEQUENCE revinfo_seq START WITH 1 INCREMENT BY 50;

-- Tabela de revisoes
CREATE TABLE revinfo (
    rev      INTEGER NOT NULL PRIMARY KEY,
    revtstmp BIGINT
);

-- Auditoria de tb_user
CREATE TABLE tb_user_aud (
    id           BIGINT   NOT NULL,
    rev          INTEGER  NOT NULL,
    revtype      SMALLINT,
    display_name VARCHAR(255),
    username     VARCHAR(255),
    email        VARCHAR(255),
    active       BOOLEAN,
    PRIMARY KEY (id, rev),
    CONSTRAINT fk_user_aud_rev FOREIGN KEY (rev) REFERENCES revinfo (rev)
);

-- Auditoria da @ElementCollection tb_user_roles
CREATE TABLE tb_user_roles_aud (
    rev     INTEGER     NOT NULL,
    revtype SMALLINT,
    user_id BIGINT      NOT NULL,
    role    VARCHAR(30) NOT NULL,
    PRIMARY KEY (rev, user_id, role),
    CONSTRAINT fk_user_roles_aud_rev FOREIGN KEY (rev) REFERENCES revinfo (rev)
);

-- Auditoria de tb_order
CREATE TABLE tb_order_aud (
    id              BIGINT  NOT NULL,
    rev             INTEGER NOT NULL,
    revtype         SMALLINT,
    date            TIMESTAMP,
    valor_inicial   NUMERIC(19, 2),
    desconto        NUMERIC(19, 2),
    valor_final     NUMERIC(19, 2),
    forma_pgto      VARCHAR(255),
    status          VARCHAR(30),
    codigo_rastreio VARCHAR(100),
    user_id         BIGINT,
    address_id      BIGINT,
    PRIMARY KEY (id, rev),
    CONSTRAINT fk_order_aud_rev FOREIGN KEY (rev) REFERENCES revinfo (rev)
);

-- Auditoria de tb_order_attachment
CREATE TABLE tb_order_attachment_aud (
    id             BIGINT  NOT NULL,
    rev            INTEGER NOT NULL,
    revtype        SMALLINT,
    order_id       BIGINT,
    type           VARCHAR(30),
    file_name      VARCHAR(255),
    content_type   VARCHAR(100),
    size_bytes     BIGINT,
    storage_key    VARCHAR(500),
    uploaded_by_id BIGINT,
    uploaded_at    TIMESTAMP,
    PRIMARY KEY (id, rev),
    CONSTRAINT fk_order_attachment_aud_rev FOREIGN KEY (rev) REFERENCES revinfo (rev)
);
