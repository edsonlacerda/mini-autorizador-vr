package br.com.miniautorizador;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MiniAutorizadorApplicationTest {

    @Test
    void iniciaServidorHttpComConexaoAoMysqlDoDesafio(@LocalServerPort int porta,
                                                       @Autowired JdbcTemplate jdbc) {
        assertThat(porta).isPositive();
        assertThat(jdbc.queryForObject("SELECT VERSION()", String.class)).startsWith("5.7.");
    }
}
