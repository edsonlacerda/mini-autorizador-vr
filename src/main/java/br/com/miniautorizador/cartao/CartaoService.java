package br.com.miniautorizador.cartao;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
class CartaoService {

    private final CartaoRepository cartoes;
    private final SaldoCartaoJdbc saldos;
    private final PasswordEncoder senhas;

    CartaoService(CartaoRepository cartoes, SaldoCartaoJdbc saldos, PasswordEncoder senhas) {
        this.cartoes = cartoes;
        this.saldos = saldos;
        this.senhas = senhas;
    }

    boolean criar(DadosCartao dados) {
        try {
            cartoes.inserir(dados.numeroCartao(), senhas.encode(dados.senha()));
            return true;
        } catch (DuplicateKeyException duplicado) {
            return false;
        }
    }

    Optional<BigDecimal> consultarSaldo(String numero) {
        return saldos.buscarSaldo(numero);
    }
}
