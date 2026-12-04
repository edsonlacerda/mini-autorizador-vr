package br.com.miniautorizador.cartao;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.Repository;

public interface CartaoRepository extends Repository<Cartao, String> {

    @Modifying
    @Query("INSERT INTO cartao (numero, senha_hash) VALUES (:numero, :senhaHash)")
    void inserir(String numero, String senhaHash);

    @Query("SELECT saldo FROM cartao WHERE numero = :numero")
    Optional<BigDecimal> buscarSaldo(String numero);

    Optional<Cartao> findById(String numero);

    Cartao save(Cartao cartao);
}
