/*
 * Pawlock — ESP32
 *
 * Estado e servo. O celular só pede concessão; quem decide fechar é este código.
 * Sem concessão válida, a tampa fecha e o buzzer avisa.
 *
 * Dependências: só o core do ESP32 (WiFi + WebServer). Nada de biblioteca extra.
 */

#include <WiFi.h>
#include <WebServer.h>

// ---------------- pinos ----------------
const uint8_t SERVO_PIN = 13;
const uint8_t BUZZER_PIN = 27;  // buzzer ativo: HIGH apita
const uint8_t LED_RED_PIN = 25;    // fechado
const uint8_t LED_GREEN_PIN = 26;  // aberto

// ---------------- ajustes ----------------
const char *AP_SSID = "pawlock";
const char *AP_PASS = "pawlock12";

const int ANGLE_CLOSED = 8;   // calibre no seu servo
const int ANGLE_OPEN = 96;

const unsigned long MOTION_MS = 4000;       // curso completo da tampa
const unsigned long LEASE_MAX_MS = 3000;    // concessão máxima aceita
const unsigned long STARVATION_MS = 12UL * 60 * 60 * 1000;  // 12 h fechado
const unsigned long FORCED_OPEN_MS = 10UL * 60 * 1000;      // 10 min aberta à força

enum State { CLOSED, OPENING, OPEN, CLOSING, FORCED_OPEN };

State state = CLOSED;
int angle = ANGLE_CLOSED;
int motionFrom = ANGLE_CLOSED;
int motionTo = ANGLE_CLOSED;
unsigned long motionStart = 0;
unsigned long leaseUntil = 0;
unsigned long closedSince = 0;
unsigned long forcedSince = 0;

WebServer server(80);

// ---------------- servo (LEDC, sem biblioteca) ----------------

void servoAttach() {
#if ESP_ARDUINO_VERSION_MAJOR >= 3
  ledcAttach(SERVO_PIN, 50, 16);
#else
  ledcSetup(0, 50, 16);
  ledcAttachPin(SERVO_PIN, 0);
#endif
}

void servoWrite(int degrees) {
  angle = constrain(degrees, 0, 180);
  unsigned long us = 500 + (unsigned long)angle * 2000 / 180;   // 500..2500 us
  uint32_t duty = (uint32_t)((uint64_t)us * 65535 / 20000);      // 50 Hz
#if ESP_ARDUINO_VERSION_MAJOR >= 3
  ledcWrite(SERVO_PIN, duty);
#else
  ledcWrite(0, duty);
#endif
}

// ---------------- tempo ----------------

// Verdadeiro quando o prazo já passou. O cast assinado resolve o estouro do millis().
bool expired(unsigned long now, unsigned long deadline) {
  return (long)(now - deadline) >= 0;
}

bool leaseActive(unsigned long now) {
  return leaseUntil != 0 && !expired(now, leaseUntil);
}

// ---------------- movimento ----------------

void startMotion(int target, State whileMoving) {
  motionFrom = angle;
  motionTo = target;
  motionStart = millis();
  state = whileMoving;
}

void startOpening() {
  if (state == FORCED_OPEN) return;
  startMotion(ANGLE_OPEN, OPENING);
}

void startClosing() {
  leaseUntil = 0;
  startMotion(ANGLE_CLOSED, CLOSING);
}

void forceOpen(unsigned long now) {
  forcedSince = now;
  startMotion(ANGLE_OPEN, FORCED_OPEN);
}

// ---------------- buzzer ----------------

void buzzer(bool on) {
  digitalWrite(BUZZER_PIN, on ? HIGH : LOW);
}

void blink(unsigned long now, unsigned long halfPeriod) {
  buzzer((now / halfPeriod) % 2 == 0);
}

// ---------------- leds ----------------

// Verde aberto, vermelho fechado. Durante o movimento, a cor do destino.
void leds() {
  bool open = state == OPEN || state == OPENING || state == FORCED_OPEN;
  digitalWrite(LED_GREEN_PIN, open ? HIGH : LOW);
  digitalWrite(LED_RED_PIN, open ? LOW : HIGH);
}

// ---------------- máquina de estados ----------------

void update() {
  unsigned long now = millis();

  if (state == OPENING || state == CLOSING || (state == FORCED_OPEN && angle != motionTo)) {
    // O buzzer acompanha o movimento: rápido fechando, lento na inanição.
    if (state == CLOSING) blink(now, 250);
    if (state == FORCED_OPEN) blink(now, 1000);

    float progress = (now - motionStart) / (float)MOTION_MS;
    if (progress >= 1.0f) progress = 1.0f;
    servoWrite(motionFrom + (int)((motionTo - motionFrom) * progress));

    if (progress >= 1.0f) {
      if (motionTo == ANGLE_CLOSED) {
        state = CLOSED;
        closedSince = now;
        buzzer(false);
      } else if (state == FORCED_OPEN) {
        // fica aberta de propósito; o alarme continua
      } else {
        state = OPEN;
      }
    }
    return;
  }

  switch (state) {
    case OPEN:
      if (!leaseActive(now)) startClosing();   // 3 s sem concessão: fecha
      break;

    case CLOSED:
      if (now - closedSince > STARVATION_MS) {
        forceOpen(now);                         // 12 h fechada: abre à força
      }
      break;

    case FORCED_OPEN:
      blink(now, 1000);                         // alarme de inanição
      if (now - forcedSince > FORCED_OPEN_MS) startClosing();
      break;

    default:
      break;
  }
}

// ---------------- HTTP ----------------

const char *stateName() {
  switch (state) {
    case CLOSED: return "closed";
    case OPENING: return "opening";
    case OPEN: return "open";
    case CLOSING: return "closing";
    case FORCED_OPEN: return "forced_open";
  }
  return "?";
}

void sendJson(int code, const String &body) {
  server.send(code, "application/json", body);
}

// Lê "ttl_ms" do corpo sem ArduinoJson.
long parseTtl(const String &body) {
  int key = body.indexOf("\"ttl_ms\"");
  if (key < 0) return -1;
  int colon = body.indexOf(':', key);
  if (colon < 0) return -1;
  return body.substring(colon + 1).toInt();
}

void handleStatus() {
  unsigned long now = millis();
  unsigned long left = leaseActive(now) ? leaseUntil - now : 0;
  unsigned long closed = (state == CLOSED) ? now - closedSince : 0;

  String body = "{";
  body += "\"state\":\"";
  body += stateName();
  body += "\",\"angle\":";
  body += angle;
  body += ",\"lease_ms\":";
  body += left;
  body += ",\"closed_ms\":";
  body += closed;
  body += "}";
  sendJson(200, body);
}

void handleLease() {
  long ttl = parseTtl(server.arg("plain"));
  if (ttl <= 0 || ttl > (long)LEASE_MAX_MS) {
    sendJson(400, "{\"error\":\"ttl_ms entre 1 e 3000\"}");
    return;
  }

  unsigned long now = millis();
  leaseUntil = now + ttl;

  // Concessão também aborta um fechamento em curso.
  if (state == CLOSING || state == CLOSED) startOpening();

  handleStatus();
}

void handleClose() {
  if (state != CLOSED) startClosing();
  else leaseUntil = 0;
  handleStatus();
}

void handleOpen() {
  if (!leaseActive(millis())) {
    sendJson(409, "{\"error\":\"abrir exige concessão\"}");
    return;
  }
  startOpening();
  handleStatus();
}

void handleNotFound() {
  sendJson(404, "{\"error\":\"rota\"}");
}

// ---------------- setup ----------------

void setup() {
  pinMode(BUZZER_PIN, OUTPUT);
  buzzer(false);

  pinMode(LED_RED_PIN, OUTPUT);
  pinMode(LED_GREEN_PIN, OUTPUT);

  servoAttach();
  servoWrite(ANGLE_CLOSED);
  state = CLOSED;
  closedSince = millis();
  leds();

  WiFi.mode(WIFI_AP);
  WiFi.softAP(AP_SSID, AP_PASS);

  server.on("/v1/status", HTTP_GET, handleStatus);
  server.on("/v1/lease", HTTP_POST, handleLease);
  server.on("/v1/close", HTTP_POST, handleClose);
  server.on("/v1/open", HTTP_POST, handleOpen);
  server.onNotFound(handleNotFound);
  server.begin();
}

void loop() {
  server.handleClient();
  update();
  leds();
}
