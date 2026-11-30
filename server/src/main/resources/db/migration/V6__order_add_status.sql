-- V6: Status do pedido e codigo de rastreio (RF07).
-- Pedidos ja existentes recebem AGUARDANDO_PAGAMENTO como default.

ALTER TABLE tb_order ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'AGUARDANDO_PAGAMENTO';
ALTER TABLE tb_order ADD COLUMN codigo_rastreio VARCHAR(100);
