package br.com.miniautorizador;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CartoesHttpTest {

    private final String numero = "0" + new BigInteger(UUID.randomUUID().toString().replace("-", ""), 16);

    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder senhas;

    @AfterEach
    void limparCartaoDeTeste() {
        jdbc.update("DELETE FROM cartao WHERE numero = ?", numero);
    }

    @Test
    void criaCartaoComSaldoInicialESenhaProtegida() {
        verificarCadastro("1234", HttpStatus.CREATED);

        assertThat(saldoGravado()).isEqualByComparingTo("500.00");
        String hash = hashGravado();
        assertThat(hash).isNotEqualTo("1234");
        assertThat(senhas.matches("1234", hash)).isTrue();
    }

    @Test
    void duplicidadeDevolveOsDadosRecebidosEPreservaSenhaESaldo() {
        verificarCadastro("1234", HttpStatus.CREATED);
        String hashOriginal = hashGravado();
        jdbc.update("UPDATE cartao SET saldo = 17.35 WHERE numero = ?", numero);

        verificarCadastro("9876", HttpStatus.UNPROCESSABLE_ENTITY);

        assertThat(hashGravado()).isEqualTo(hashOriginal);
        assertThat(saldoGravado()).isEqualByComparingTo("17.35");
    }

    @Test
    void rejeitaCadastroSemSenha() {
        var resposta = http.postForEntity("/cartoes", Map.of("numeroCartao", numero), String.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cartao WHERE numero = ?", Integer.class, numero))
                .isZero();
    }

    @Test
    void consultaSaldoComoDecimalComDuasCasas() {
        verificarCadastro("1234", HttpStatus.CREATED);
        verificarSaldoHttp("500.00");

        jdbc.update("UPDATE cartao SET saldo = 495.15 WHERE numero = ?", numero);
        verificarSaldoHttp("495.15");
    }

    @Test
    void cartaoInexistenteRetorna404ComCorpoVazio() {
        var resposta = http.getForEntity("/cartoes/{numero}", byte[].class, numero);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(resposta.getBody()).isNullOrEmpty();
    }

    private void verificarSaldoHttp(String saldoEsperado) {
        var resposta = http.getForEntity("/cartoes/{numero}", String.class, numero);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resposta.getBody()).isEqualTo(saldoEsperado);
    }

    private void verificarCadastro(String senha, HttpStatus status) {
        var dados = Map.of("numeroCartao", numero, "senha", senha);
        var resposta = http.postForEntity("/cartoes", dados, JsonNode.class);
        JsonNode esperado = json.valueToTree(dados);
        assertThat(resposta.getStatusCode()).isEqualTo(status);
        assertThat(resposta.getBody()).isEqualTo(esperado);
    }

    private String hashGravado() {
        return jdbc.queryForObject("SELECT senha_hash FROM cartao WHERE numero = ?", String.class, numero);
    }

    private BigDecimal saldoGravado() {
        return jdbc.queryForObject("SELECT saldo FROM cartao WHERE numero = ?", BigDecimal.class, numero);
    }
}
