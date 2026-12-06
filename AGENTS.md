# AGENTS.md

Projeto **low cost, mínimo absoluto, simplicidade acima de tudo**.

Antes de escrever código ou sugerir peça, pergunte: *dá para fazer com menos?*
Se der, faça com menos.

## Não adicionar

Balança, infravermelho, fim de curso, encoder, potenciômetro, driver de motor,
atuador linear, segundo motor, peça 3D, nuvem.

Exceção só por falha real em teste, com aprovação.

## Invariantes

1. Começa fechado; não abre sozinho.
2. Abrir exige concessão (TTL 3 s, renovada a cada 1 s).
3. Sem concessão por 3 s → fecha.
4. App caído → fecha em ~12 s com buzzer.
5. Fechar é abortável (`/v1/open`).
6. Sem energia → a tampa cai fechada.
7. Fechado por 12 h → abre à força e alarme.
8. O ESP32 recusa ordem que viole 1–3.

## Protocolo

`GET /v1/status` · `POST /v1/lease {"ttl_ms":3000}` · `POST /v1/close` ·
`POST /v1/open`

## Modelo

`tetef`, `tess`, `ferinha`, `desconhecida`. Abre com tetef/tess ≥ 0.75. Revoga
com ferinha ≥ 0.45. Desconhecida não abre.

## Código

Identificadores em inglês; comentários em português. Sem abstração para uso
único, sem dependência nova. Arquivo > 300 linhas é erro.
