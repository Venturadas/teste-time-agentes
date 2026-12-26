#!/bin/sh
# Executado pela imagem do PostgreSQL só na primeira subida, com o volume vazio.
# É separado porque a imagem rodaria todo .sql da pasta de inicialização, e
# permissoes.sql deve rodar apenas dentro dos bancos do projeto.
set -eu
psql -X -q -U postgres -d postgres -f /infra/criar-papeis.sql
