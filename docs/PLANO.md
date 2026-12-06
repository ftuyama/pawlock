# Plano

Sem gravação prévia. O app no S9 detecta ao vivo, você nomeia clicando, e a
partir daí ele reconhece. Cada fase paga a próxima.

| Fase | O quê | R$ | Tempo |
|---|---|---|---|
| 0 | App de rotulagem ao vivo no S9, sem servo (tampa virtual) | 0 | 1–2 sem |
| 1 | ESP32 + servo: a tampa virtual vira servo | 105–175 | 1 fim de semana |
| 2 | Caixa, tampa, articulação | 0–145 | 1 fim de semana |
| 3 | 2 semanas de uso real | 0 | 2 sem |

**Total:** R$ 105–320.

## Portão da fase 0

Fica dentro do app: um contador por par de gatas, atualizado a cada visita.

`ferinha → abriria` = a tampa virtual ficou aberta por ≥ 1 s com a Ferinha na
frente da tigela.

- **<1%** das visitas → segue.
- **1–5%** → mudar câmera, distância ou luz e usar mais uma semana.
- **>5%** → o projeto precisa mudar antes de comprar hardware.

Nada é comprado antes da fase 0.

## Regra

Cada fase paga a próxima. Nenhuma peça nova entra sem uma falha real observada
em teste.
