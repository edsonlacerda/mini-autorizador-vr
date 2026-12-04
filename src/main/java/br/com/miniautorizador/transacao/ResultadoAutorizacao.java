package br.com.miniautorizador.transacao;

enum ResultadoAutorizacao {
    OK,
    CARTAO_INEXISTENTE,
    SENHA_INVALIDA,
    SALDO_INSUFICIENTE
}
