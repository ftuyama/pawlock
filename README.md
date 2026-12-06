# Pawlock

Comedouro que fecha quando a Ferinha se aproxima, para ela não comer a ração da
Tetef e da Tess.

**1 celular (S9) + 1 ESP32 + 1 servo + 1 tampa. Eletrônica: R$ 105–175.**

![diagrama](docs/diagrama.svg)

## Documentos

- [`docs/SISTEMA.md`](docs/SISTEMA.md) — como funciona, mecânica, segurança
- [`docs/PLANO.md`](docs/PLANO.md) — fases e custo
- [`docs/BOM.md`](docs/BOM.md) — o que comprar
- [`android/`](android/README.md) — app do S9 (detecta, nomeia, reconhece)
- [`esp32/`](esp32/README.md) — firmware (estado, servo, concessão)
- [`PENDENTE.md`](PENDENTE.md) — o que falta e como medir
- [`AGENTS.md`](AGENTS.md) — regras para mexer no código

## Status

- [x] projeto definido
- [x] materiais definidos — carrinho montado (Usinainfo, R$ 173,49)
- [ ] comprar materiais — só depois do portão da fase 0
- [ ] fase 0 — app de rotulagem ao vivo, medir se as gatas são distinguíveis
- [ ] fase 1 — ESP32 + servo (tampa virtual vira servo)
- [ ] fase 2 — caixa e tampa
- [ ] fase 3 — 2 semanas de uso real
