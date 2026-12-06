# Materiais

Duas lojas. A Usinainfo fecha tudo em um pedido; a MakerHero é mais barata, mas
não vende cabo micro USB.

| Item | Usinainfo | MakerHero |
|---|---|---|
| ESP32 DevKit (WROOM-32, micro USB) | 68,23 | 49,30 |
| Servo MG996R | 79,26 | 42,65 |
| Capacitor 1000 µF 25 V | 2,56 | 0,85 |
| Cabo micro USB 50 cm | 7,67 | — |
| Buzzer ativo (módulo) | 8,34 | 4,18 |
| Jumpers macho-fêmea | 7,44 | 7,50 |
| **Total no Pix** | **173,49** | **104,50** + cabo |

Preços de dez/2026. Carrinhos montados nas duas lojas.

- **Fonte:** o carregador de celular 5 V / 2 A que você já tem.
- **Caixa, tampa, dobradiça, tigela, espuma da borda e suporte do celular:** o
  que tiver em casa.
- **LED e fusível:** opcionais.

## Faltou na lista

Três coisas que a montagem precisa e o carrinho não tem:

1. **3 jumpers fêmea-fêmea para o buzzer.** O macho-fêmea só serve no servo:
   fêmea no pino do ESP32, macho no conector fêmea do servo. O buzzer padrão tem
   pino macho, e macho não entra em macho. Pacote de 10: ~R$ 5–10. Se o módulo
   vier com cabo fêmea-fêmea, não precisa.
2. **Como prender o capacitor.** Ele vem com duas pernas soltas, sem terminal.
   O mais barato é soldar a perna longa (+) no fio V+ do servo, a curta (−) no
   GND, o mais perto do conector possível, e isolar com termorretrátil.
3. **Ferro de solda e estanho**, se não tiver. Além do capacitor, muitos DevKits
   e módulos de buzzer vêm com a barra de pinos solta. Sem ferro, compre o ESP32
   com os pinos já soldados (ou peça para soldar).

Sem ferro de solda, a alternativa é uma **mini protoboard 400 pontos** (~R$ 15)
e 3 jumpers macho-macho para o servo; o capacitor e o resto encaixam nela.

**Cabo:** o micro USB precisa ser de **dados**, não só de carga. Cabo de carga
não grava o firmware.

**Total real:** some ~R$ 10–15 aos R$ 104–175 (ou o ferro, se faltar).

## Por que cada item

- **MG996R, não SG90** — o SG90 não segura a tampa.
- **Buzzer não é opcional.** O `SISTEMA.md` usa buzzer nos invariantes 4 e 7
  (celular caído e 12 h fechado).
- **Jumpers macho-fêmea** — o servo tem conector fêmea e o ESP32 pino macho:
  fêmea no ESP32, macho no servo. No buzzer é macho-macho, então fêmea-fêmea.
- **Dois ESP32** se puder (+R$ 49–68): um queimado não para o projeto.
