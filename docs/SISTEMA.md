# Sistema

## Partes

| Parte | Papel |
|---|---|
| Galaxy S9 | câmera, detecção, nomeação, decisão, Wi-Fi |
| ESP32 | estado e servo |
| Servo MG996R | abre e fecha a tampa |
| Tampa | cobre a tigela |

## Como você usa

1. Abre o app. Câmera ao vivo, retângulo verde em cima de cada gato.
2. Caixa sem nome mostra `?`. Toca na caixa → painel **Quem é?**
   `[Tetef] [Tess] [Ferinha] [+ nova]`.
3. `+ nova` → digita o nome e confirma.
4. O app guarda os últimos recortes daquele gato como exemplos dela. Em ~1 s a
   caixa já mostra o nome.
5. Na tela **Galeria** cada gata tem um interruptor **pode abrir** e a lista de
   exemplos (dá para apagar os ruins).

Nomear não autoriza. Autorizar é um toque separado, e toda gata nova nasce
como **não autorizada**.

## Como reconhece

Duas redes prontas, nenhum treino:

| Etapa | Modelo | Papel |
|---|---|---|
| Detecção | EfficientDet-Lite0 (COCO, classe `cat`) | desenha a caixa |
| Identidade | MobileNetV3 como extrator de embedding | vetor por recorte |

Reconhecer = comparar o vetor do recorte com os exemplos da galeria
(similaridade de cosseno, média dos 3 melhores). Nomear sempre adiciona
exemplos; corrigir é tocar de novo e escolher outro nome.

- Melhor similaridade < **0,70** → `?` (desconhecida, não abre).
- Melhor e segunda melhor empatadas a menos de **0,05** → `?` (ambígua, não abre).
- Exemplo novo entra na galeria só quando você nomeia. O dataset cresce usando
  o app, não antes dele.

## Decisão

- Abre só com uma gata **autorizada** reconhecida na frente da tigela.
- Qualquer outra coisa (`?`, Ferinha, ambígua) → não abre, e fecha se estiver
  aberto.
- A cada 1 s o app renova a concessão enquanto a condição vale. Sem concessão
  por 3 s, o ESP32 fecha sozinho.

## Segurança

- Fechado por padrão. Abrir exige concessão do celular (TTL 3 s, renovada a
  cada 1 s).
- Fechamento em ~4 s; o celular analisa a 10 fps e aborta se aparecer gato.
- Se o celular cair, a concessão vence em 3 s e a tampa fecha em ~7 s, com
  buzzer. Garantia de tampa fechada em ≤ 12 s.
- Tampa leve (<300 g), borda macia.
- Fechado por 12 h → abre à força e alarme (proteção contra inanição).
- O botão de teste da tela mantém a tampa aberta por até 60 s, ignorando o modo
  virtual. É só de bancada: sem concessão renovada, o ESP32 fecha igual.

A câmera é o único sensor, inclusive de segurança. É a troca aceita para manter
o projeto simples e barato.

## Protocolo

| Rota | Efeito |
|---|---|
| `GET /v1/status` | estado atual |
| `POST /v1/lease {"ttl_ms":3000}` | autoriza abrir |
| `POST /v1/close` | revoga e fecha |
| `POST /v1/open` | aborta fechamento |

ESP32 em softAP, IP `192.168.4.1`.

## Mecânica

Caixa aberta, tigela no fundo, tampa articulada na traseira presa no eixo do
servo. Fechada, apoia numa borda com espuma. Ressalto de 10 mm na frente: a gata
não tem onde pegar para levantar com o focinho.

Sem energia o servo solta e a tampa cai fechada por gravidade. A abertura manual
é só levantar com a mão.

![diagrama](diagrama.svg)

## Limites

- A câmera precisa ver o gato inteiro: ~1,5–2 m da tigela, um pouco acima. Grudada
  na tigela o detector não acha a caixa.
- Detector COCO pode falhar em ambiente escuro ou gato de cabeça baixa. Plano B:
  diferença de frame (câmera e tigela fixas) para achar quem se mexe.
- Embedding de uso geral não é especialista em gato. Se a Ferinha ficar parecida
  demais, a galeria já rotulada vira o dataset para treinar algo melhor.
