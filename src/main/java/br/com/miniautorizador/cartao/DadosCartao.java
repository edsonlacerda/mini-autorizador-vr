package br.com.miniautorizador.cartao;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

record DadosCartao(@NotBlank String senha,
                   @NotNull @Pattern(regexp = "[0-9]{1,64}") String numeroCartao) {

    @Override
    public String toString() {
        return "DadosCartao[credenciais omitidas]";
    }
}
