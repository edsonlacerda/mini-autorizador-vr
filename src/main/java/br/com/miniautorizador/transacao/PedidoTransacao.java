package br.com.miniautorizador.transacao;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

record PedidoTransacao(@NotNull @Pattern(regexp = "[0-9]{1,64}") String numeroCartao,
                       @NotBlank String senhaCartao,
                       @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal valor) {

    @Override
    public String toString() {
        return "PedidoTransacao[credenciais omitidas]";
    }
}
