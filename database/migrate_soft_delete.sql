USE `sigpesq`;

ALTER TABLE `participante`
    ADD COLUMN `ativo` CHAR(1) NOT NULL DEFAULT 'S' CHECK (`ativo` IN ('S', 'N'));

ALTER TABLE `projeto`
    ADD COLUMN `ativo` CHAR(1) NOT NULL DEFAULT 'S' CHECK (`ativo` IN ('S', 'N'));

ALTER TABLE `financiamento`
    ADD COLUMN `ativo` CHAR(1) NOT NULL DEFAULT 'S' CHECK (`ativo` IN ('S', 'N'));

ALTER TABLE `producao_cientifica`
    ADD COLUMN `ativo` CHAR(1) NOT NULL DEFAULT 'S' CHECK (`ativo` IN ('S', 'N'));

ALTER TABLE `vinculo_participacao_projeto`
    ADD COLUMN `ativo` CHAR(1) NOT NULL DEFAULT 'S' CHECK (`ativo` IN ('S', 'N'));

ALTER TABLE `vinculo_financiamento_projeto`
    ADD COLUMN `ativo` CHAR(1) NOT NULL DEFAULT 'S' CHECK (`ativo` IN ('S', 'N'));

ALTER TABLE `vinculo_participante_producao`
    ADD COLUMN `ativo` CHAR(1) NOT NULL DEFAULT 'S' CHECK (`ativo` IN ('S', 'N'));
