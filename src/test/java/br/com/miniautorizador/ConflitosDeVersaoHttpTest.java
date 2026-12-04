package br.com.miniautorizador;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import br.com.miniautorizador.cartao.Cartao;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.relational.core.mapping.event.AfterConvertCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY;

@Import(ConflitosDeVersaoHttpTest.DebitosConcorrentes.class)
class ConflitosDeVersaoHttpTest extends CenarioHttp {

    @Autowired DebitosConcorrentes concorrentes;

    @AfterEach
    void limparAgendamento() {
        concorrentes.agendados.remove(numero);
    }

    @Test
    void releOSaldoAposUmConflitoERetornaOMotivoDeNegocio() {
        verificarCadastro("1234", CREATED);
        concorrentes.agendar(numero, new BigDecimal("500.00"));

        verificarTransacao(numero, "1234", "10.00", UNPROCESSABLE_ENTITY, "SALDO_INSUFICIENTE");
        verificarSaldoHttp("0.00");
    }

    @Test
    void reaplicaODebitoUmaVezSobreOSaldoAtualizado() {
        verificarCadastro("1234", CREATED);
        concorrentes.agendar(numero, BigDecimal.TEN);

        verificarTransacao(numero, "1234", "12.34", CREATED, "OK");
        verificarSaldoHttp("477.66");
    }

    @Test
    void tresConflitosEsgotamAsTentativasSemDebitarOValorDoPedido() {
        verificarCadastro("1234", CREATED);
        concorrentes.agendar(numero, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE);

        var resposta = http.postForEntity("/transacoes", pedido(numero, "1234", "10.00"), String.class);
        assertThat(resposta.getStatusCode()).isEqualTo(SERVICE_UNAVAILABLE);
        assertThat(resposta.getBody()).isNullOrEmpty();
        verificarSaldoHttp("497.00");

        verificarTransacao(numero, "1234", "10.00", CREATED, "OK");
        verificarSaldoHttp("487.00");
    }

    // Efetiva um débito em outra conexão depois da leitura e antes do save no fluxo HTTP.
    static class DebitosConcorrentes implements AfterConvertCallback<Cartao> {
        private final Map<String, Queue<BigDecimal>> agendados = new ConcurrentHashMap<>();
        private final JdbcTemplate jdbc;
        private final TransactionTemplate outraTransacao;

        DebitosConcorrentes(JdbcTemplate jdbc, PlatformTransactionManager transacoes) {
            this.jdbc = jdbc;
            outraTransacao = new TransactionTemplate(transacoes);
            outraTransacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        }

        void agendar(String numero, BigDecimal... valores) {
            agendados.put(numero, new ConcurrentLinkedQueue<>(List.of(valores)));
        }

        @Override
        public Cartao onAfterConvert(Cartao lido) {
            var fila = agendados.get(lido.numero());
            BigDecimal valor = fila == null ? null : fila.poll();
            if (valor != null) {
                outraTransacao.executeWithoutResult(status ->
                        jdbc.update("UPDATE cartao SET saldo = saldo - ? WHERE numero = ?", valor, lido.numero()));
            }
            return lido;
        }
    }
}
