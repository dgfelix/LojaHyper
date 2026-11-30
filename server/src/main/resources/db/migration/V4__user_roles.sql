-- V4: Perfis de usuario (RF02). Tabela de join @ElementCollection.
-- admin    -> ADMIN
-- test     -> OPERADOR
-- test1    -> VISUALIZADOR

CREATE TABLE tb_user_roles (
    user_id BIGINT      NOT NULL,
    role    VARCHAR(30) NOT NULL,
    PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES tb_user (id)
);

INSERT INTO tb_user_roles (user_id, role)
SELECT id, 'ROLE_ADMIN' FROM tb_user WHERE username = 'admin';

INSERT INTO tb_user_roles (user_id, role)
SELECT id, 'ROLE_OPERADOR' FROM tb_user WHERE username = 'test';

INSERT INTO tb_user_roles (user_id, role)
SELECT id, 'ROLE_VISUALIZADOR' FROM tb_user WHERE username = 'test1';
