-- Cria as tabelas do Cobraí, com regras e índices.
-- As regras do contrato se repetem aqui porque o banco é a última defesa:
-- valem até para um erro no back-end ou uma alteração feita à mão.

CREATE TABLE usuario (
    id bigint GENERATED ALWAYS AS IDENTITY,
    nome varchar(100) NOT NULL,
    email varchar(254) NOT NULL,
    senha_hash varchar(100) NOT NULL,
    CONSTRAINT pk_usuario PRIMARY KEY (id),
    CONSTRAINT uk_usuario_email UNIQUE (email),
    CONSTRAINT ck_usuario_nome CHECK (btrim(nome) <> ''),
    -- Só minúsculas: sem isso, Ana@x.com e ana@x.com seriam duas contas.
    CONSTRAINT ck_usuario_email CHECK (btrim(email) <> '' AND email = lower(email)),
    CONSTRAINT ck_usuario_senha_hash CHECK (btrim(senha_hash) <> '')
);

CREATE TABLE cliente (
    id bigint GENERATED ALWAYS AS IDENTITY,
    usuario_id bigint NOT NULL,
    -- Ordem alfabética do português: na ordem padrão deste servidor, "Álvaro"
    -- viria depois de "Zeca". Vale também para lower(nome).
    nome varchar(120) COLLATE "pt-BR-x-icu" NOT NULL,
    telefone varchar(15),
    email varchar(254),
    CONSTRAINT pk_cliente PRIMARY KEY (id),
    -- O id já é único sozinho. Este par existe para ser o alvo da chave
    -- estrangeira composta de cobranca.
    CONSTRAINT uk_cliente_usuario_id UNIQUE (usuario_id, id),
    CONSTRAINT fk_cliente_usuario FOREIGN KEY (usuario_id)
        REFERENCES usuario (id) ON DELETE NO ACTION,
    CONSTRAINT ck_cliente_nome CHECK (btrim(nome) <> ''),
    -- DDI + número, só dígitos: é o formato que o link do WhatsApp aceita.
    CONSTRAINT ck_cliente_telefone CHECK (telefone ~ '^[0-9]{8,15}$'),
    CONSTRAINT ck_cliente_email CHECK (btrim(email) <> '' AND email = lower(email))
);

-- Lista de clientes: do usuário, em ordem de nome sem diferenciar maiúsculas.
CREATE INDEX ix_cliente_usuario_nome ON cliente (usuario_id, lower(nome), id);

-- Não há coluna de situação: ela muda sozinha com o passar dos dias,
-- então é calculada por data_pagamento e vencimento.
CREATE TABLE cobranca (
    id bigint GENERATED ALWAYS AS IDENTITY,
    usuario_id bigint NOT NULL,
    cliente_id bigint NOT NULL,
    descricao varchar(200) NOT NULL,
    valor numeric(12, 2) NOT NULL,
    vencimento date NOT NULL,
    data_pagamento date,
    CONSTRAINT pk_cobranca PRIMARY KEY (id),
    -- O par garante que o cliente é do mesmo usuário da cobrança.
    -- Sem cascata: excluir cliente com cobrança falha, mesmo com
    -- requisições simultâneas.
    CONSTRAINT fk_cobranca_cliente FOREIGN KEY (usuario_id, cliente_id)
        REFERENCES cliente (usuario_id, id) ON DELETE NO ACTION,
    CONSTRAINT ck_cobranca_descricao CHECK (btrim(descricao) <> ''),
    CONSTRAINT ck_cobranca_valor CHECK (valor BETWEEN 0.01 AND 9999999.99),
    CONSTRAINT ck_cobranca_vencimento
        CHECK (vencimento BETWEEN DATE '2000-01-01' AND DATE '2100-12-31'),
    CONSTRAINT ck_cobranca_data_pagamento
        CHECK (data_pagamento BETWEEN DATE '2000-01-01' AND DATE '2100-12-31')
);

-- Um índice atende a lista, os filtros por situação e o painel. Em ordem
-- decrescente o PostgreSQL põe os nulos primeiro: vêm as abertas, por
-- vencimento, e depois as pagas, da mais recente para a mais antiga.
CREATE INDEX ix_cobranca_usuario_pagamento_vencimento
    ON cobranca (usuario_id, data_pagamento DESC, vencimento, id);

-- Verificação da chave estrangeira ao excluir um cliente. O PostgreSQL não
-- cria índice para chave estrangeira sozinho.
CREATE INDEX ix_cobranca_usuario_cliente ON cobranca (usuario_id, cliente_id);
