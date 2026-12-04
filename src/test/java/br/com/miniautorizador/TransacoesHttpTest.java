package br.com.miniautorizador;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY;

class TransacoesHttpTest extends CenarioHttp {

    @Test
    void aprovaDebitoEmCentavos() {
        verificarCadastro("1234", CREATED);
        verificarTransacao(numero, "1234", "4.85", CREATED, "OK");
        verificarSaldoHttp("495.15");
    }

    @Test
    void autorizaValorIgualAoSaldo() {
        verificarCadastro("1234", CREATED);
        verificarTransacao(numero, "1234", "500.00", CREATED, "OK");
        verificarSaldoHttp("0.00");
    }

    @Test
    void cartaoInexistenteTemPrecedencia() {
        verificarTransacao(numero, "errada", "999.00", UNPROCESSABLE_ENTITY, "CARTAO_INEXISTENTE");
    }

    @Test
    void saldoInsuficientePreservaSaldoDisponivel() {
        verificarCadastro("1234", CREATED);
        verificarTransacao(numero, "1234", "500.01", UNPROCESSABLE_ENTITY, "SALDO_INSUFICIENTE");
        verificarSaldoHttp("500.00");
    }

    @Test
    void senhaInvalidaMesmoQuandoOSaldoEstaZerado() {
        verificarCadastro("1234", CREATED);
        verificarTransacao(numero, "1234", "500.00", CREATED, "OK");
        verificarTransacao(numero, "errada", "0.01", UNPROCESSABLE_ENTITY, "SENHA_INVALIDA");
        verificarSaldoHttp("0.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-0.01", "1.001", "10000000000000.00"})
    void valorForaDoContratoRetorna400EPreservaSaldo(String valor) {
        verificarCadastro("1234", CREATED);
        var resposta = http.postForEntity("/transacoes", pedido(numero, "1234", valor), String.class);
        assertThat(resposta.getStatusCode()).isEqualTo(BAD_REQUEST);
        assertThat(resposta.getBody()).isNullOrEmpty();
        verificarSaldoHttp("500.00");
    }
}
