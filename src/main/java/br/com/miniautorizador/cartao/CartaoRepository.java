package br.com.miniautorizador.cartao;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class CartaoRepository {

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
}
