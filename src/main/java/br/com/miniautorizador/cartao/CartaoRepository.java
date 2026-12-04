package br.com.miniautorizador.cartao;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CartaoRepository {

    private final JdbcClient jdbc;

    CartaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean inserirSeNovo(String numero, String senhaHash) {
        try {
            jdbc.sql("INSERT INTO cartao (numero, senha_hash) VALUES (:numero, :hash)")
                    .param("numero", numero)
                    .param("hash", senhaHash)
                    .update();
            return true;
        } catch (DuplicateKeyException duplicado) {
            return false;
        }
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
