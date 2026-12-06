# Pendente

Estado em 06/12: app roda no S9 (SM-G9600), detecta gato, nomeia e reconhece.
Bancada de avaliação pronta. Tampa **aberta por padrão** (decisão de 06/12).

## A decisão do aberto por padrão

A tampa só fecha quando reconhece uma gata bloqueada. Isso troca a natureza do
sistema: antes, não reconhecer a Ferinha não abria nada; agora, não reconhecer
ela é o mesmo que não haver ela.

- [ ] Medir a taxa de erro dela com a câmera fixa, antes de confiar
- [ ] Se passar de 1%, voltar ao fechado por padrão (a linha antiga está no
      histórico do git, commit anterior ao `04f055e`)

Consequência nos contadores: `abriria p/ errada` conta quando **você nomeia como
bloqueada uma caixa que o app mostrou como `?`** e ela já estava ali há 1 s ou
mais. É o único jeito de medir o recall: o app não sabe que era a Ferinha até
você dizer. Antes o contador dependia da própria decisão e nunca incrementava.

## Agora — bloqueado por dados

A bancada mede consistência, não discriminação. Com uma gata só não dá para
saber se o layout de cor separa as três ou se deixa todas parecidas.

- [ ] Montar o celular no lugar definitivo (o mesmo para todas as coletas)
- [ ] Apagar os 30 recortes antigos da Ferinha (feitos na mão, duas cenas
      incompatíveis) — Galeria → apagar
- [ ] Nomear cada gata em **2 visitas** (momentos diferentes do dia)
- [ ] Rodar a matriz de confusão e decidir o limiar

## Próximo, em ordem

1. **Layout de cor no app** — só depois da matriz dizer que separa. Hoje ele dá
   0,913 entre visitas contra 0,659 do embedding, mas isso foi com uma gata.
   Portar `color_layout()` do `tools/eval.py` para Kotlin e recalibrar
   `MATCH_SCORE`.
2. **Lógica de decisão** (não depende de dados, fecha o buraco de segurança):
   - zona da tigela calibrada uma vez
   - Ferinha na zona → fecha e trava 5 s, mesmo depois que ela sai
   - voto temporal: fecha com 5 de 8 leituras concordando; abre em 1 (com o
     aberto por padrão, fechar precisa de evidência firme)
3. **Presença independente do detector** — diferença contra quadro de fundo na
   zona. Detecta bicho mesmo quando o COCO falha (gato de cabeça baixa).
4. **Softmax assimétrico** — substitui o kNN; erro Ferinha→autorizada pesa 10×.
   Treina no celular a cada nomeação.
5. **Active learning** — fim do dia, no máximo 3 perguntas, só sobre `?` e sobre
   aberturas com outro bicho na zona. Um toque = um negativo difícil.
   Nunca auto-rotular.
6. **Alarme de deriva** — se a similaridade de uma gata com os próprios exemplos
   cair, avisa (câmera movida, luz nova, gata diferente usando o nome).

## Depois — hardware

- [ ] Calibrar `ANGLE_CLOSED` / `ANGLE_OPEN` com o servo solto
- [ ] `VIRTUAL_LID = false` e testar o botão de teste contra o ESP32
- [ ] Caixa, tampa e articulação

## Como medir

```sh
# puxar os recortes do celular
adb shell run-as br.pawlock ls files/galeria/<gata> | tr -d '\r' | grep '\.jpg$' \
  | while read -r f; do adb exec-out run-as br.pawlock cat "files/galeria/<gata>/$f" \
  > "tools/crops/<gata>/$f"; done

# medir
.venv/bin/python tools/eval.py --feature both --leave-one-session-out --stress
```

`--feature embed|color|both` compara as features. `--no-gray-world` testa sem
normalização de branco.

## Primeira medição (30 recortes, só Ferinha, celular na mão)

| | embedding | layout de cor |
|---|---|---|
| entre visitas | 0,659 | 0,913 |
| dentro da visita | 0,868 | — |

O 0,659 era artefato: a visita 1 foi com o celular colado na gata, a 2 a 2 m.
Por isso o recorte passou a ser a caixa inteira com margem (commit `04f055e`).
Esse número precisa ser refeito com a câmera fixa.

## Critério de pronto

- Ferinha: **0 aberturas** em ≥ 300 encontros
- `?` em < 5% das visitas
- decisão em < 1,5 s da chegada
- ≥ 95% de acerto por gata no `--stress`
- dois gatos na zona → fecha; 40% de oclusão → não abre para a errada
