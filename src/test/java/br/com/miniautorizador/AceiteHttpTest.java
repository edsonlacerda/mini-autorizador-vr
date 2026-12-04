package br.com.miniautorizador;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY;

class AceiteHttpTest extends CenarioHttp {

    private static final Pattern PORTA_TOMCAT = Pattern.compile("Tomcat started on port (\\d+) ");

    @Test
    void executaASequenciaDoAvaliador() {
        verificarCadastro("1234", CREATED);
        verificarSaldoHttp("500.00");
        verificarTransacao(numero, "1234", "4.85", CREATED, "OK");
        verificarSaldoHttp("495.15");
        verificarTransacao(numero, "1234", "495.15", CREATED, "OK");
        verificarSaldoHttp("0.00");

        verificarTransacao(numero, "1234", "0.01", UNPROCESSABLE_ENTITY, "SALDO_INSUFICIENTE");
        verificarSaldoHttp("0.00");
        verificarTransacao(numero, "errada", "0.01", UNPROCESSABLE_ENTITY, "SENHA_INVALIDA");
        verificarSaldoHttp("0.00");
        verificarTransacao(novoNumero(), "1234", "0.01", UNPROCESSABLE_ENTITY, "CARTAO_INEXISTENTE");
        verificarSaldoHttp("0.00");
    }

    @RepeatedTest(3)
    void apenasUmaDasDuasInstanciasDebitaOUltimoSaldo(@TempDir Path temporario) throws Exception {
        verificarDoisDebitos(temporario, "10.00", tuple(422, "SALDO_INSUFICIENTE"));
    }

    @RepeatedTest(3)
    void duasInstanciasAprovamQuandoHaSaldoParaAmbas(@TempDir Path temporario) throws Exception {
        verificarDoisDebitos(temporario, "20.00", tuple(201, "OK"));
    }

    private void verificarDoisDebitos(Path temporario, String saldoInicial, Tuple outraResposta) throws Exception {
        verificarCadastro("1234", CREATED);
        var debitoPreparacao = new BigDecimal("500.00").subtract(new BigDecimal(saldoInicial));
        verificarTransacao(numero, "1234", debitoPreparacao.toPlainString(), CREATED, "OK");
        verificarSaldoHttp(saldoInicial);

        Path log = temporario.resolve("segunda-instancia.log");
        Process segundaInstancia = iniciarOutraJvm(log);
        try {
            int porta = aguardarPorta(segundaInstancia, log);
            var primeiro = cliente(http.getRootUri());
            var segundo = cliente("http://127.0.0.1:" + porta);
            var saldoAntes = segundo.getForEntity("/cartoes/{numero}", String.class, numero);
            assertThat(saldoAntes.getStatusCode()).isEqualTo(OK);
            assertThat(saldoAntes.getBody()).isEqualTo(saldoInicial);

            var largada = new CyclicBarrier(2);
            var dados = pedido(numero, "1234", "10.00");
            try (var executor = Executors.newFixedThreadPool(2)) {
                var primeira = executor.submit(debitoAoSinal(primeiro, dados, largada));
                var segunda = executor.submit(debitoAoSinal(segundo, dados, largada));
                var respostas = List.of(primeira.get(30, TimeUnit.SECONDS), segunda.get(30, TimeUnit.SECONDS));
                assertThat(respostas).extracting(r -> r.getStatusCode().value(), ResponseEntity::getBody)
                        .containsExactlyInAnyOrder(tuple(201, "OK"), outraResposta);
            }
            verificarSaldoHttp("0.00");
            assertThat(segundo.getForObject("/cartoes/{numero}", String.class, numero)).isEqualTo("0.00");
        } finally {
            segundaInstancia.destroy();
            if (!segundaInstancia.waitFor(5, TimeUnit.SECONDS)) {
                segundaInstancia.destroyForcibly().waitFor();
            }
        }
    }

    private static Callable<ResponseEntity<String>> debitoAoSinal(TestRestTemplate cliente, Map<String, Object> dados,
                                                                 CyclicBarrier largada) {
        return () -> {
            largada.await(10, TimeUnit.SECONDS);
            return cliente.postForEntity("/transacoes", dados, String.class);
        };
    }

    private static TestRestTemplate cliente(String url) {
        return new TestRestTemplate(new RestTemplateBuilder().rootUri(url)
                .connectTimeout(Duration.ofSeconds(5)).readTimeout(Duration.ofSeconds(20)));
    }

    private static Process iniciarOutraJvm(Path log) throws IOException {
        String java = ProcessHandle.current().info().command().orElseThrow();
        String jar = Objects.requireNonNull(System.getProperty("autorizador.jar"), "Execute os testes pelo Gradle");
        return new ProcessBuilder(java, "-jar", jar, "--server.port=0", "--server.address=127.0.0.1",
                "--spring.output.ansi.enabled=never")
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
    }

    private static int aguardarPorta(Process processo, Path log) {
        return await().atMost(Duration.ofSeconds(60)).until(() -> {
            String saida = Files.readString(log);
            if (!processo.isAlive()) {
                throw new IllegalStateException("A segunda instância encerrou durante a inicialização.\n" + saida);
            }
            var porta = PORTA_TOMCAT.matcher(saida);
            return porta.find() ? Integer.valueOf(porta.group(1)) : null;
        }, Objects::nonNull);
    }
}
