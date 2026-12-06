# ESP32

Estado e servo. Não decide nada sozinho: só obedece à concessão que o celular
renova e fecha quando ela vence.

## Ligação

| ESP32 | Onde |
|---|---|
| GPIO 13 | sinal do servo (laranja/branco) |
| GPIO 27 | buzzer ativo (+) |
| GND | GND comum: ESP32 + fonte + servo |

- O servo **não** vai no 5 V do ESP32. Use a fonte de 5 V / 2 A e ligue os GNDs.
- 1000 µF entre V+ e GND do servo, o mais perto dele possível: o MG996R dá
  picos de 2 A e derruba o ESP32 sem isso.
- Buzzer **ativo** (aquele de 3 pinos que apita com HIGH). Passivo não apita com
  `digitalWrite`.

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
