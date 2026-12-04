package br.com.miniautorizador;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class CenarioHttp {

    final String numero = novoNumero();
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;

    static String novoNumero() {
        return "0" + new BigInteger(UUID.randomUUID().toString().replace("-", ""), 16);
    }

    @AfterEach
    void limparCartaoDeTeste() {
        jdbc.update("DELETE FROM cartao WHERE numero = ?", numero);
    }

    void verificarCadastro(String senha, HttpStatus status) {
        var dados = Map.of("numeroCartao", numero, "senha", senha);
        var resposta = http.postForEntity("/cartoes", dados, JsonNode.class);
        JsonNode esperado = json.valueToTree(dados);
        assertThat(resposta.getStatusCode()).isEqualTo(status);
        assertThat(resposta.getBody()).isEqualTo(esperado);
    }

    void verificarSaldoHttp(String saldoEsperado) {
        var resposta = http.getForEntity("/cartoes/{numero}", String.class, numero);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resposta.getBody()).isEqualTo(saldoEsperado);
    }

    static Map<String, Object> pedido(String numero, String senha, String valor) {
        return Map.of("numeroCartao", numero, "senhaCartao", senha, "valor", new BigDecimal(valor));
    }

    void verificarTransacao(String numeroCartao, String senha, String valor, HttpStatus status, String motivo) {
        var resposta = http.postForEntity("/transacoes", pedido(numeroCartao, senha, valor), String.class);
        verificarResultado(resposta, status, motivo);
    }

    static void verificarResultado(ResponseEntity<String> resposta, HttpStatus status, String motivo) {
        assertThat(resposta.getStatusCode()).isEqualTo(status);
        assertThat(resposta.getHeaders().getContentType()).isNotNull()
                .matches(tipo -> tipo.isCompatibleWith(MediaType.TEXT_PLAIN));
        assertThat(resposta.getBody()).isEqualTo(motivo);
    }
}
