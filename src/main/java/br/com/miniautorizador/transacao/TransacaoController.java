package br.com.miniautorizador.transacao;

import jakarta.validation.Valid;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TransacaoController {

    private final AutorizacaoService autorizador;

    TransacaoController(AutorizacaoService autorizador) {
        this.autorizador = autorizador;
    }

    @PostMapping("/transacoes")
    ResponseEntity<String> autorizar(@Valid @RequestBody PedidoTransacao pedido) {
        var resultado = autorizador.autorizar(pedido);
        var status = resultado == ResultadoAutorizacao.OK ? HttpStatus.CREATED : HttpStatus.UNPROCESSABLE_ENTITY;
        return ResponseEntity.status(status).contentType(MediaType.TEXT_PLAIN).body(resultado.name());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Void> conflitosDeVersaoEsgotados() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }
}
