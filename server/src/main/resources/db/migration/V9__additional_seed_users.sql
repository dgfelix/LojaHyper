-- V9: Ampliacao do seed de usuarios de teste.
-- Alem dos 3 existentes (admin ADMIN, test OPERADOR, test1 VISUALIZADOR),
-- adiciona admin2 (ADMIN) e operador2 (OPERADOR) para totalizar 5 usuarios:
--   admin     - ADMIN
--   admin2    - ADMIN
--   test      - OPERADOR
--   operador2 - OPERADOR
--   test1     - VISUALIZADOR
-- Todos com senha '123' (mesmo hash BCrypt dos usuarios existentes).

INSERT INTO tb_user (display_name, username, password, email, active)
VALUES ('Administrador 2', 'admin2',
        '$2a$10$.PVIfB07x.SfMYTcToxL0.yxcLWU0GbS2NUO1W1QAvqMm/TsFhVem',
        'admin2@trabalho-hyper.local', TRUE);

INSERT INTO tb_user (display_name, username, password, email, active)
VALUES ('Operador 2', 'operador2',
        '$2a$10$.PVIfB07x.SfMYTcToxL0.yxcLWU0GbS2NUO1W1QAvqMm/TsFhVem',
        'operador2@trabalho-hyper.local', TRUE);

INSERT INTO tb_user_roles (user_id, role)
SELECT id, 'ROLE_ADMIN' FROM tb_user WHERE username = 'admin2';

INSERT INTO tb_user_roles (user_id, role)
SELECT id, 'ROLE_OPERADOR' FROM tb_user WHERE username = 'operador2';
