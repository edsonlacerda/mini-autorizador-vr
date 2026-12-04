package br.com.miniautorizador.cartao;

import java.math.BigDecimal;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.InsertOnlyProperty;
import org.springframework.data.relational.core.mapping.Table;

@Table("cartao")
public record Cartao(@Id String numero,
                     @InsertOnlyProperty @Column("senha_hash") String senhaHash,
                     BigDecimal saldo,
                     @Version Long versao) {

    public Cartao debitar(BigDecimal valor) {
        return new Cartao(numero, senhaHash, saldo.subtract(valor), versao);
    }

    @Override
    public String toString() {
        return "Cartao[credenciais omitidas]";
    }
}
