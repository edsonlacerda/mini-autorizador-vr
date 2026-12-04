package br.com.miniautorizador.cartao;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SaldoCartaoJdbc {

    private final JdbcClient jdbc;

    SaldoCartaoJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<BigDecimal> buscarSaldo(String numero) {
        return jdbc.sql("SELECT saldo FROM cartao WHERE numero = :numero")
                .param("numero", numero)
                .query(BigDecimal.class)
                .optional();
    }

    public Optional<CartaoParaDebito> bloquearParaDebito(String numero) {
        return jdbc.sql("SELECT senha_hash, saldo FROM cartao WHERE numero = :numero FOR UPDATE")
                .param("numero", numero)
                .query((rs, linha) -> new CartaoParaDebito(rs.getString("senha_hash"), rs.getBigDecimal("saldo")))
                .optional();
    }

    public void debitar(String numero, BigDecimal valor) {
        int atualizados = jdbc.sql("UPDATE cartao SET saldo = saldo - :valor WHERE numero = :numero")
                .param("valor", valor)
                .param("numero", numero)
                .update();
        if (atualizados != 1) {
            throw new IllegalStateException("O débito deveria atualizar exatamente um cartão bloqueado");
        }
    }

    public record CartaoParaDebito(String senhaHash, BigDecimal saldo) {}
}
