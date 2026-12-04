package br.com.miniautorizador;

import java.math.BigDecimal;

import br.com.miniautorizador.cartao.CartaoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpStatus.CREATED;

class VersaoCartaoTest extends CenarioHttp {

    @Autowired CartaoRepository cartoes;

    @Test
    void saveRejeitaVersaoAntigaEPreservaODebitoJaConfirmado() {
        verificarCadastro("1234", CREATED);
        var primeiraLeitura = cartoes.findById(numero).orElseThrow();
        var segundaLeitura = cartoes.findById(numero).orElseThrow();

        var gravado = cartoes.save(primeiraLeitura.debitar(new BigDecimal("10.00")));
        assertThat(gravado.versao()).isOne();
        assertThatThrownBy(() -> cartoes.save(segundaLeitura.debitar(new BigDecimal("30.00"))))
                .isInstanceOf(OptimisticLockingFailureException.class);

        verificarSaldoHttp("490.00");
        assertThat(cartoes.findById(numero).orElseThrow().versao()).isOne();
    }

    @Test
    void debitoDaMainInvalidaLeituraFeitaAntesDele() {
        verificarCadastro("1234", CREATED);
        var leitura = cartoes.findById(numero).orElseThrow();
        jdbc.update("UPDATE cartao SET saldo = saldo - 5.00 WHERE numero = ?", numero);

        assertThatThrownBy(() -> cartoes.save(leitura.debitar(BigDecimal.TEN)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        verificarSaldoHttp("495.00");
    }
}
