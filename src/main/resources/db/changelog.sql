--liquibase formatted sql

--changeset mini-autorizador:1
CREATE TABLE IF NOT EXISTS cartao (
    numero VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    senha_hash VARCHAR(128) CHARACTER SET ascii NOT NULL,
    saldo DECIMAL(15, 2) NOT NULL DEFAULT 500.00,
    PRIMARY KEY (numero)
) ENGINE=InnoDB;

--changeset mini-autorizador:2
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'cartao' AND column_name = 'versao'
ALTER TABLE cartao ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;

--changeset mini-autorizador:3
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema = DATABASE() AND trigger_name = 'cartao_versao_legado'
-- O débito da main atualiza apenas o saldo. Ele também deve invalidar uma leitura otimista.
CREATE TRIGGER cartao_versao_legado BEFORE UPDATE ON cartao FOR EACH ROW
SET NEW.versao = IF(NEW.versao = OLD.versao, OLD.versao + 1, NEW.versao);
