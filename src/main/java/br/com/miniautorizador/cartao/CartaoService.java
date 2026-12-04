package br.com.miniautorizador.cartao;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
class CartaoService {

    private final CartaoRepository cartoes;
    private final PasswordEncoder senhas;

    CartaoService(CartaoRepository cartoes, PasswordEncoder senhas) {
        this.cartoes = cartoes;
        this.senhas = senhas;
    }

    boolean criar(DadosCartao dados) {
        return cartoes.inserirSeNovo(dados.numeroCartao(), senhas.encode(dados.senha()));
    }

    Optional<BigDecimal> consultarSaldo(String numero) {
        return cartoes.buscarSaldo(numero);
    }
}
