# ESP32

Estado e servo. Não decide nada sozinho: só obedece à concessão que o celular
renova e fecha quando ela vence.

## Ligação

![circuito da ligação](../docs/circuito.svg)

| ESP32 | Onde |
|---|---|
| 5V | servo V+ (vermelho) |
| GND | servo GND (marrom) + buzzer GND + capacitor − |
| GPIO 13 | sinal do servo (laranja) |
| 3V3 | buzzer VCC |
| GPIO 27 | buzzer I/O |
| GPIO 25 | LED vermelho (fechado), via 220 Ω |
| GPIO 26 | LED verde (aberto), via 220 Ω |

- O servo **não** vai no 3V3. O V+ sai do pino **5V**, que é o mesmo 5 V do
  carregador USB (5 V / 2 A), não o regulador da placa.
- 1000 µF entre V+ e GND do servo, o mais perto do conector dele possível: o
  MG996R dá picos de 2 A e derruba o ESP32 sem isso.
- Buzzer **ativo** (aquele de 3 pinos que apita com HIGH). Passivo não apita com
  `digitalWrite`.
- LEDs 5 mm: perna longa (anodo) → resistor de 220 Ω → GPIO; perna curta (catodo)
  → GND. Verde aceso = aberto, vermelho aceso = fechado.
- Se o ESP32 reiniciar quando o servo mexe, aí sim separe a alimentação do servo
  com uma fonte 5 V própria — falha real, não prevenção.

## Montagem

Com o carregador fora da tomada:

1. Encaixe o ESP32 na protoboard, atravessando o canal central.
2. Servo: três jumpers macho-macho. Marrom → GND, vermelho → 5V, laranja →
   GPIO 13.
3. Capacitor: perna longa (+) no trilho de 5V, curta (−) no GND, o mais perto
   possível do servo.
4. Buzzer: encaixe os três pinos na placa — VCC → 3V3, GND → GND, I/O →
   GPIO 27.
5. LEDs: GPIO 25 → 220 Ω → LED vermelho → GND; GPIO 26 → 220 Ω → LED verde →
   GND. Perna longa no resistor.
6. Confira no multímetro que 5V não dá curto com GND.
7. Ligue o carregador e meça: 5V ≈ 5 V entre 5V e GND, 3V3 ≈ 3,3 V.
8. Grave o firmware e teste `open`/`close` com o servo solto. Só depois prenda o
   servo na tampa e calibre `ANGLE_CLOSED` e `ANGLE_OPEN`.

Sem protoboard: servo com macho-fêmea, buzzer com fêmea-fêmea, e solde o
capacitor nos fios do servo (perna longa no V+). Os LEDs entram do mesmo jeito.

## Gravar

Só o core do ESP32, nenhuma biblioteca extra.

```sh
arduino-cli core install esp32:esp32
arduino-cli compile --fqbn esp32:esp32:esp32 esp32/pawlock
arduino-cli upload -p /dev/cu.usbserial-XXXX --fqbn esp32:esp32:esp32 esp32/pawlock
```

Na IDE do Arduino: placa *ESP32 Dev Module*, abrir `pawlock/pawlock.ino`,
carregar.

## Rede

O ESP32 sobe um AP: `pawlock` / `pawlock12`, em `192.168.4.1`.

## Testar

```sh
curl -s http://192.168.4.1/v1/status
curl -s -X POST http://192.168.4.1/v1/lease -d '{"ttl_ms":3000}'
curl -s -X POST http://192.168.4.1/v1/lease -d '{"ttl_ms":5000}'   # 400
curl -s -X POST http://192.168.4.1/v1/open                          # 409 se sem concessão
curl -s -X POST http://192.168.4.1/v1/close
```

Renove a concessão a cada 1 s e veja a tampa ficar aberta; pare de renovar e ela
fecha em ~7 s.

## Tempo

| Evento | Quando |
|---|---|
| Concessão vence | 3 s após a última renovação |
| Fechamento começa | junto, com o buzzer piscando |
| Tampa fechada | ~4 s depois (7 s no total) |
| Garantia | fechada em ≤ 12 s após a última concessão |
| Inanição | 12 h fechada → abre à força e apita por 10 min |

## Regras que o firmware impõe

- `/v1/lease` recusa `ttl_ms` fora de 1..3000. Não existe concessão longa.
- `/v1/open` só é aceito com concessão ativa; senão `409`. O celular não abre
  nada por conta própria.
- Concessão durante o fechamento aborta o fechamento.
- Reboot = fechado, sem concessão.

## O que ele não sabe

Não há fim de curso. O firmware manda o servo para o ângulo fechado e assume que
fechou; se a tampa travar em algo, o servo fica empurrando. Corte a energia se
ouvir o servo zumbindo por muito tempo.

Os ângulos `ANGLE_CLOSED` e `ANGLE_OPEN` são para calibrar no seu servo antes de
prender a tampa.
