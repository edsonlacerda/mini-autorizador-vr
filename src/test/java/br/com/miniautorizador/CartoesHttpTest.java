package br.com.miniautorizador;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class CartoesHttpTest extends CenarioHttp {

    @Autowired PasswordEncoder senhas;

    @Test
    void criaCartaoComSaldoInicialESenhaProtegida() {
        verificarCadastro("1234", HttpStatus.CREATED);

        assertThat(saldoGravado()).isEqualByComparingTo("500.00");
        assertThat(versaoGravada()).isZero();
        String hash = hashGravado();
        assertThat(hash).isNotEqualTo("1234");
        assertThat(senhas.matches("1234", hash)).isTrue();
    }

    @Test
    void duplicidadeDevolveOsDadosRecebidosEPreservaSenhaESaldo() {
        verificarCadastro("1234", HttpStatus.CREATED);
        String hashOriginal = hashGravado();
        jdbc.update("UPDATE cartao SET saldo = 17.35 WHERE numero = ?", numero);

        Long versaoAntesDaDuplicidade = versaoGravada();
        verificarCadastro("9876", HttpStatus.UNPROCESSABLE_ENTITY);

        assertThat(hashGravado()).isEqualTo(hashOriginal);
        assertThat(versaoGravada()).isEqualTo(versaoAntesDaDuplicidade);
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
    void consultaDistingueZerosAEsquerdaEPreservaAVersao() {
        verificarCadastro("1234", HttpStatus.CREATED);
        verificarSaldoHttp("500.00");

        var semZero = http.getForEntity("/cartoes/{numero}", byte[].class, numero.substring(1));
        assertThat(semZero.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(semZero.getBody()).isNullOrEmpty();
        assertThat(versaoGravada()).isZero();
    }

    @Test
    void cartaoInexistenteRetorna404ComCorpoVazio() {
        var resposta = http.getForEntity("/cartoes/{numero}", byte[].class, numero);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(resposta.getBody()).isNullOrEmpty();
    }

    @Test
    void escritaDaImplementacaoOriginalTambemIncrementaAVersao() {
        jdbc.update("INSERT INTO cartao (numero, senha_hash) VALUES (?, ?)", numero, "hash-de-teste");
        assertThat(versaoGravada()).isZero();

        jdbc.update("UPDATE cartao SET saldo = saldo - 10.00 WHERE numero = ?", numero);

        assertThat(versaoGravada()).isOne();
        assertThat(saldoGravado()).isEqualByComparingTo("490.00");
    }

    private Long versaoGravada() {
        return jdbc.queryForObject("SELECT versao FROM cartao WHERE numero = ?", Long.class, numero);
    }

    private String hashGravado() {
        return jdbc.queryForObject("SELECT senha_hash FROM cartao WHERE numero = ?", String.class, numero);
    }

    private BigDecimal saldoGravado() {
        return jdbc.queryForObject("SELECT saldo FROM cartao WHERE numero = ?", BigDecimal.class, numero);
    }
}
