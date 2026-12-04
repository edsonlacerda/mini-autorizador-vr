package br.com.miniautorizador.cartao;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cartoes")
class CartaoController {

    private final CartaoService cartoes;

    CartaoController(CartaoService cartoes) {
        this.cartoes = cartoes;
    }

    @PostMapping
    ResponseEntity<DadosCartao> criar(@Valid @RequestBody DadosCartao dados) {
        boolean criado = cartoes.criar(dados);
        return ResponseEntity.status(criado ? HttpStatus.CREATED : HttpStatus.UNPROCESSABLE_ENTITY).body(dados);
    }

    @GetMapping("/{numeroCartao}")
    ResponseEntity<BigDecimal> consultarSaldo(@PathVariable String numeroCartao) {
        return ResponseEntity.of(cartoes.consultarSaldo(numeroCartao));
    }
}
