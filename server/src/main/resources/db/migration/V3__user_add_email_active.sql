-- V3: Campos email e active no usuario (RF01/RF02).
-- active = false por padrao; usuarios de seed ficam ativos para continuarem logaveis.

ALTER TABLE tb_user ADD COLUMN email VARCHAR(255);
ALTER TABLE tb_user ADD COLUMN active BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE tb_user SET active = TRUE WHERE username IN ('admin', 'test', 'test1');
UPDATE tb_user SET email  = 'admin@trabalho-hyper.local' WHERE username = 'admin';
UPDATE tb_user SET email  = 'operador@trabalho-hyper.local' WHERE username = 'test';
UPDATE tb_user SET email  = 'visualizador@trabalho-hyper.local' WHERE username = 'test1';
