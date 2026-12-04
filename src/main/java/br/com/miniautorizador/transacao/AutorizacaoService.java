package br.com.miniautorizador.transacao;

import br.com.miniautorizador.cartao.CartaoRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class AutorizacaoService {

    private final CartaoRepository cartoes;
    private final PasswordEncoder senhas;
    private final TransactionTemplate novaTransacao;
    private final RetryTemplate conflitosDeVersao = RetryTemplate.builder()
            .maxAttempts(3)
            .retryOn(OptimisticLockingFailureException.class)
            .build();

    AutorizacaoService(CartaoRepository cartoes, PasswordEncoder senhas, PlatformTransactionManager transacoes) {
        this.cartoes = cartoes;
        this.senhas = senhas;
        this.novaTransacao = new TransactionTemplate(transacoes);
        this.novaTransacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    ResultadoAutorizacao autorizar(PedidoTransacao pedido) {
        return conflitosDeVersao.execute(tentativa -> novaTransacao.execute(status -> avaliarEDebitar(pedido)));
    }

    private ResultadoAutorizacao avaliarEDebitar(PedidoTransacao pedido) {
        var encontrado = cartoes.findById(pedido.numeroCartao());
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
        cartoes.save(cartao.debitar(pedido.valor()));
        return ResultadoAutorizacao.OK;
    }
}
