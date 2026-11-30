-- V5: token de ativacao para autocadastro (RF01).

ALTER TABLE tb_user ADD COLUMN activation_token VARCHAR(100);
ALTER TABLE tb_user ADD COLUMN activation_token_expires_at TIMESTAMP;
