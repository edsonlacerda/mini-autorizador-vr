package br.com.miniautorizador.transacao;

import br.com.miniautorizador.cartao.CartaoRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AutorizacaoService {

    private final CartaoRepository cartoes;
    private final PasswordEncoder senhas;

    AutorizacaoService(CartaoRepository cartoes, PasswordEncoder senhas) {
        this.cartoes = cartoes;
        this.senhas = senhas;
    }

    @Transactional
    public ResultadoAutorizacao autorizar(PedidoTransacao pedido) {
        var encontrado = cartoes.bloquearParaDebito(pedido.numeroCartao());
        if (encontrado.isEmpty()) {
            return ResultadoAutorizacao.CARTAO_INEXISTENTE;
        }
        var cartao = encontrado.orElseThrow();
        if (!senhas.matches(pedido.senhaCartao(), cartao.senhaHash())) {
            return ResultadoAutorizacao.SENHA_INVALIDA;
        }
        if (cartao.saldo().compareTo(pedido.valor()) < 0) {
            return ResultadoAutorizacao.SALDO_INSUFICIENTE;
        }
        cartoes.debitar(pedido.numeroCartao(), pedido.valor());
        return ResultadoAutorizacao.OK;
    }
}
