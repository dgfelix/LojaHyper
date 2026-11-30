package br.edu.utfpr.pb.pw44s.server.model;

/** Situacoes possiveis do pedido (RF07). */
public enum OrderStatus {
    AGUARDANDO_PAGAMENTO,
    PAGO,
    EM_SEPARACAO,
    EM_TRANSPORTE,
    ENTREGUE,
    CANCELADO
}
