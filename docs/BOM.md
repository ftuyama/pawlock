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
- **Fusível:** opcional. **LEDs de estado:** verde = aberto, vermelho = fechado.

## Faltou na lista

Três coisas que a montagem precisa e o carrinho não tem:

1. **Protoboard 400 pontos.** É nela que o capacitor entra nos trilhos de 5 V e
   GND, sem solda. O ESP32 e o buzzer espetam direto.
2. **3 jumpers macho-macho.** O servo tem conector fêmea; os macho-macho ligam
   ele à protoboard.
3. **2 LEDs 5 mm** (verde e vermelho) e **2 resistores de 220 Ω**. Cada LED
   precisa do resistor em série; sem ele queima nos 3,3 V. Verde aceso = aberto,
   vermelho aceso = fechado.

Os 3 jumpers fêmea-fêmea só seriam necessários na montagem sem placa (buzzer
direto no ESP32); com a protoboard, o buzzer usa macho-fêmea. Ficam de reserva.

**Sem solda:** ferro e estanho saíram do carrinho. O capacitor e o servo vão
direto na placa.

**Cabo:** o micro USB precisa ser de **dados**, não só de carga. Cabo de carga
não grava o firmware.

**Total real:** a MakerHero ficou em 12 itens / R$ 138,38 (R$ 142,31 no Pix com
frete J&T). A Usinainfo ficou em 12 itens / R$ 220,47 (≈R$ 208,90 no Pix).

## Por que cada item

- **MG996R, não SG90** — o SG90 não segura a tampa.
- **Buzzer não é opcional.** O `SISTEMA.md` usa buzzer nos invariantes 4 e 7
  (celular caído e 12 h fechado).
- **Jumpers macho-fêmea** — o servo tem conector fêmea e o ESP32 pino macho:
  fêmea no ESP32, macho no servo. No buzzer é macho-macho, então fêmea-fêmea.
- **Dois ESP32** se puder (+R$ 49–68): um queimado não para o projeto.
