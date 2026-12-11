#include <AccelStepper.h>
#include <Preferences.h>
#include <esp_system.h>

// =============================================
// BASS Expo firmware — motors on the Accord perfboard
// Stepper (ULN2003):   lock / unlock
// DC motor (L298N):    "engine", runs 10 s after an authorized ignition scan
// HC-SR04 sensor:      face-auth trigger (person walks up)
// Pi link:             GPIO UART (Serial2), same wires as the Accord build
// =============================================

// Pi link (Serial2). Pi GPIO14/TXD -> GPIO16, Pi GPIO15/RXD <- GPIO17, GND-GND
const int PI_RX = 16;
const int PI_TX = 17;
const unsigned long PI_BAUD = 115200;
HardwareSerial& piLink = Serial2;

// Stepper via ULN2003, on the perfboard's old relay outputs
const int STEP_IN1 = 26;
const int STEP_IN2 = 27;
const int STEP_IN3 = 32;
const int STEP_IN4 = 33;

// DC motor via L298N: ENA jumper cap ON (always enabled), IN2 wired to GND,
// so IN1 alone switches the motor (HIGH = on at full speed, LOW = off).
const int ENGINE_PIN = 12;  // L298N IN1 (GPIO12 is a boot strapping pin: IN1 must not pull it HIGH at boot)

// HC-SR04 (ECHO through the 1k/2k divider; GPIO34 has no internal pull-down)
const int TRIG_PIN = 21;
const int ECHO_PIN = 34;

// 28BYJ-48 in half-step mode: 4096 steps = one full turn, 1024 = a quarter turn.
// Locked = 180 deg (pointing west). Unlock turns 90 deg clockwise to 90 deg
// (pointing north); lock turns back counter-clockwise to 180 deg.
const int LOCK_STEPS = 1024;
// Sign of the steps that turn the shaft clockwise: +1 or -1.
// If unlock turns counter-clockwise, flip this.
const int CLOCKWISE = 1;
const long LOCKED_POSITION = 0;
const long UNLOCKED_POSITION = CLOCKWISE * LOCK_STEPS;

// How long the "engine" runs after an authorized ignition scan
const unsigned long ENGINE_RUN_MS = 10000;
// Wait for the Pi to answer a face-auth request before giving up
const unsigned long AUTH_TIMEOUT_MS = 30000;
// Presence detection (cm). Between PRESENT_CM and GONE_CM keeps the current state
const float PRESENT_CM = 20.0;
const float GONE_CM = 30.0;
const int PRESENCE_READINGS = 3;
const unsigned long SENSOR_INTERVAL_MS = 100;
const unsigned long ECHO_TIMEOUT_US = 25000;
// Echoes shorter than ~2 cm are noise, not a person
const unsigned long MIN_ECHO_US = 116;
// After a scan, don't scan again until the person leaves or this much time passes
const unsigned long REARM_MS = 10000;
// After an authorized unlock, wait this long before the automatic ignition scan
const unsigned long AUTO_IGNITION_MS = 5000;

// Typed commands on the USB serial monitor (bench testing)
const bool ALLOW_USB_COMMANDS = true;
const size_t MAX_LINE_LENGTH = 64;

AccelStepper lockMotor(AccelStepper::HALF4WIRE, STEP_IN1, STEP_IN3, STEP_IN2, STEP_IN4);

// Lock state saved in flash so a reset or power loss doesn't forget where the lock is
Preferences lockStore;

bool motorRunning = false;
unsigned long engineStartedAt = 0;
bool locked = false;
bool stepperMoving = false;
// A JOG move only repositions the shaft; the lock state stays the same
bool jogging = false;

// Authentication state machine
enum AuthState { IDLE, WAITING_AUTH };
enum AuthPurpose { PURPOSE_UNLOCK, PURPOSE_IGNITION };

AuthState authState = IDLE;
AuthPurpose pendingPurpose = PURPOSE_UNLOCK;
unsigned long authStartedAt = 0;
uint32_t authBootNonce = 0;
uint32_t authRequestCounter = 0;
char pendingRequestId[17] = "";

// Presence sensor
bool personPresent = false;
int nearCount = 0;
int farCount = 0;
unsigned long lastSensorRead = 0;
bool sensorArmed = true;
unsigned long disarmedAt = 0;
bool autoIgnitionPending = false;
unsigned long autoIgnitionFrom = 0;

// Serial line buffers
char piLine[MAX_LINE_LENGTH + 1];
size_t piLineLength = 0;
bool piLineOverflow = false;
char usbLine[MAX_LINE_LENGTH + 1];
size_t usbLineLength = 0;
bool usbLineOverflow = false;

// ── Reporting ────────────────────────────────────────────────────────────

// Status lines go to the Pi (it ignores what it doesn't parse) and the USB log
void report(const char* text) {
  piLink.println(text);
  Serial.println(text);
}

const char* controllerLockState() {
  if (stepperMoving) {
    return locked ? "LOCKING" : "UNLOCKING";
  }
  return locked ? "LOCKED" : "UNLOCKED";
}

// "STATE 1 <lock> <ignition>" is what the Pi reads for the phone's status.
// The Pi polls STATUS every 3 s, so those replies skip the USB log.
void sendControllerState(bool logUsb) {
  char line[32];
  snprintf(line, sizeof(line), "STATE 1 %s %s", controllerLockState(), motorRunning ? "ON" : "OFF");
  piLink.println(line);
  if (logUsb) {
    Serial.println(line);
  }
}

// ── Setup ────────────────────────────────────────────────────────────────

void setup() {
  // Motor off before anything else so it can't twitch at boot
  pinMode(ENGINE_PIN, OUTPUT);
  digitalWrite(ENGINE_PIN, LOW);

  Serial.begin(115200);
  piLink.begin(PI_BAUD, SERIAL_8N1, PI_RX, PI_TX);
  authBootNonce = esp_random();

  // Stepper
  lockMotor.setMaxSpeed(800);
  lockMotor.setAcceleration(400);

  // Restore the last completed lock position without moving (first boot: unlocked)
  lockStore.begin("carlock", false);
  locked = lockStore.getBool("locked", false);
  lockMotor.setCurrentPosition(locked ? LOCKED_POSITION : UNLOCKED_POSITION);

  // Distance sensor
  pinMode(TRIG_PIN, OUTPUT);
  digitalWrite(TRIG_PIN, LOW);
  pinMode(ECHO_PIN, INPUT);

  Serial.println("=== BASS Expo ESP ===");
  Serial.println("USB commands: lock, unlock, on, off, status, jog <steps>");
  Serial.println("Walking up sends START_AUTH <UNLOCK|IGNITION> <request_id> to the Pi");
  report(locked ? "Restored state: Locked" : "Restored state: Unlocked");
  sendControllerState(true);
}

// ── Motors ───────────────────────────────────────────────────────────────

void engineOn() {
  engineStartedAt = millis();
  if (motorRunning) {
    return;
  }
  digitalWrite(ENGINE_PIN, HIGH);
  motorRunning = true;
  report("Engine ON");
  sendControllerState(true);
}

void engineOff() {
  digitalWrite(ENGINE_PIN, LOW);
  if (!motorRunning) {
    return;
  }
  motorRunning = false;
  report("Engine OFF");
  sendControllerState(true);
}

// Fail-safe: the engine always stops on its own, even if the Pi link drops
void checkEngineTimer() {
  if (motorRunning && millis() - engineStartedAt >= ENGINE_RUN_MS) {
    report("Engine run time over");
    engineOff();
  }
}

void releaseStepper() {
  digitalWrite(STEP_IN1, LOW);
  digitalWrite(STEP_IN2, LOW);
  digitalWrite(STEP_IN3, LOW);
  digitalWrite(STEP_IN4, LOW);
}

// Returns true if the lock starts moving
bool lockCar() {
  if (locked && !stepperMoving) {
    report("Already locked");
    return false;
  }
  report("Locking...");
  lockMotor.moveTo(LOCKED_POSITION);
  locked = true;
  stepperMoving = true;
  sendControllerState(true);
  return true;
}

// Returns true if the lock starts moving
bool unlockCar() {
  if (!locked && !stepperMoving) {
    report("Already unlocked");
    return false;
  }
  report("Unlocking...");
  lockMotor.moveTo(UNLOCKED_POSITION);
  locked = false;
  stepperMoving = true;
  sendControllerState(true);
  return true;
}

void runStepper() {
  if (!stepperMoving) {
    return;
  }
  lockMotor.run();
  if (lockMotor.distanceToGo() == 0) {
    stepperMoving = false;
    releaseStepper();
    if (jogging) {
      // Wherever the shaft is now becomes the position for the current state
      jogging = false;
      lockMotor.setCurrentPosition(locked ? LOCKED_POSITION : UNLOCKED_POSITION);
      report(locked ? "Jog done: this is now the Locked position" : "Jog done: this is now the Unlocked position");
      return;
    }
    lockStore.putBool("locked", locked);
    report(locked ? "Locked" : "Unlocked");
    sendControllerState(true);
  }
}

// ── Presence sensor ──────────────────────────────────────────────────────

// Returns distance in cm, or -1 for no valid echo (counts toward "gone")
float readDistanceCm() {
  // A working sensor idles ECHO LOW; HIGH before triggering means a bad or floating line
  if (digitalRead(ECHO_PIN) == HIGH) return -1;
  digitalWrite(TRIG_PIN, LOW);
  delayMicroseconds(2);
  digitalWrite(TRIG_PIN, HIGH);
  delayMicroseconds(10);
  digitalWrite(TRIG_PIN, LOW);
  unsigned long us = pulseIn(ECHO_PIN, HIGH, ECHO_TIMEOUT_US);
  if (us < MIN_ECHO_US) return -1;  // timeout (0) or noise glitch
  return us / 58.0;
}

// Don't scan again until the person leaves or REARM_MS passes
void disarmSensor() {
  sensorArmed = false;
  disarmedAt = millis();
}

void rearmSensor() {
  if (!sensorArmed) {
    sensorArmed = true;
    Serial.println("Re-armed");
  }
}

void requestAuth();

void pollSensor() {
  // pulseIn blocks up to 25 ms, so never read while the stepper moves or a scan runs
  if (authState != IDLE || stepperMoving || motorRunning) {
    return;
  }
  if (millis() - lastSensorRead < SENSOR_INTERVAL_MS) {
    return;
  }
  lastSensorRead = millis();

  float cm = readDistanceCm();
  if (cm > 0 && cm <= PRESENT_CM) {
    farCount = 0;
    if (nearCount < PRESENCE_READINGS) nearCount++;
  } else if (cm < 0 || cm >= GONE_CM) {
    nearCount = 0;
    if (farCount < PRESENCE_READINGS) farCount++;
  } else {
    nearCount = 0;
    farCount = 0;
  }

  if (!personPresent && nearCount >= PRESENCE_READINGS) {
    personPresent = true;
    Serial.printf("Presence detected (%.0f cm)\n", cm);
  } else if (personPresent && farCount >= PRESENCE_READINGS) {
    personPresent = false;
    report("Person gone");
    rearmSensor();
  }

  // After an authorized unlock: one ignition scan once the wait is over,
  // even if the person has stepped out of sensor range
  if (autoIgnitionPending) {
    if (millis() - autoIgnitionFrom < AUTO_IGNITION_MS) {
      return;
    }
    autoIgnitionPending = false;
    if (!locked && !stepperMoving && !motorRunning) {
      report("Starting scheduled ignition scan");
      requestAuth();
    }
    return;
  }

  if (!sensorArmed && millis() - disarmedAt >= REARM_MS) {
    rearmSensor();
  }
  if (personPresent && sensorArmed) {
    requestAuth();
  }
}

// ── Authentication flow ──────────────────────────────────────────────────

void sendAuthMessage(const char* command, const char* requestId) {
  piLink.print(command);
  piLink.print(" ");
  piLink.println(requestId);
  Serial.print(command);
  Serial.print(" ");
  Serial.println(requestId);
}

void invalidateAuthRequest() {
  authState = IDLE;
  pendingRequestId[0] = '\0';
}

bool authRequestExpired() {
  return authState == WAITING_AUTH
      && millis() - authStartedAt >= AUTH_TIMEOUT_MS;
}

void cancelPendingAuth(const char* reason) {
  if (authState != WAITING_AUTH) {
    return;
  }
  sendAuthMessage("AUTH_CANCEL", pendingRequestId);
  Serial.print("Authentication cancelled: ");
  Serial.println(reason);
  invalidateAuthRequest();
}

void expireAuthRequest() {
  cancelPendingAuth("timeout");
  disarmSensor();
}

void createRequestId() {
  authRequestCounter++;
  snprintf(
    pendingRequestId,
    sizeof(pendingRequestId),
    "%08lX%08lX",
    static_cast<unsigned long>(authBootNonce),
    static_cast<unsigned long>(authRequestCounter)
  );
}

void requestAuth() {
  if (authState != IDLE) {
    return;
  }
  if (motorRunning) {
    Serial.println("Engine already running; trigger ignored");
    return;
  }
  pendingPurpose = locked ? PURPOSE_UNLOCK : PURPOSE_IGNITION;
  authState = WAITING_AUTH;
  authStartedAt = millis();
  createRequestId();
  sendAuthMessage(
    pendingPurpose == PURPOSE_UNLOCK ? "START_AUTH UNLOCK" : "START_AUTH IGNITION",
    pendingRequestId
  );
}

void finishDeniedAuth() {
  invalidateAuthRequest();
  disarmSensor();
}

void acceptAuthorizedReply() {
  char requestId[17];
  strcpy(requestId, pendingRequestId);

  if (pendingPurpose == PURPOSE_UNLOCK) {
    if (!unlockCar()) {
      sendAuthMessage("AUTH_CANCEL", requestId);
      finishDeniedAuth();
      return;
    }
    sendAuthMessage("AUTH_ACK", requestId);
    invalidateAuthRequest();
    disarmSensor();
    autoIgnitionPending = true;
    autoIgnitionFrom = millis();
    return;
  }

  if (locked) {
    // Car was relocked while the ignition scan ran
    report("Car is locked; ignition not started");
    sendAuthMessage("AUTH_CANCEL", requestId);
    finishDeniedAuth();
    return;
  }

  engineOn();
  sendAuthMessage("AUTH_ACK", requestId);
  invalidateAuthRequest();
  disarmSensor();
}

void handleAuthReply(const char* cmd, const char* requestId) {
  if (authState != WAITING_AUTH) {
    Serial.print("Ignored ");
    Serial.print(cmd);
    Serial.println(": no authentication pending");
    return;
  }
  // A reply at or after the deadline cannot revive an expired request.
  if (authRequestExpired()) {
    expireAuthRequest();
    Serial.print("Ignored expired reply: ");
    Serial.println(cmd);
    return;
  }
  if (strcmp(requestId, pendingRequestId) != 0) {
    Serial.print("Ignored ");
    Serial.print(cmd);
    Serial.println(": request ID does not match");
    return;
  }
  if (strcmp(cmd, "AUTH_PENDING") == 0) {
    authStartedAt = millis();
    Serial.println("Pi is scanning...");
  } else if (strcmp(cmd, "AUTHORIZED") == 0) {
    Serial.println("Access granted");
    acceptAuthorizedReply();
  } else {
    Serial.print("Access not granted: ");
    Serial.println(cmd);
    finishDeniedAuth();
  }
}

void checkAuthTimeout() {
  if (authRequestExpired()) {
    report("No reply from Pi; authentication timed out");
    expireAuthRequest();
  }
}

// ── Serial commands ──────────────────────────────────────────────────────

bool isAuthReplyCommand(const char* command) {
  return strcmp(command, "AUTH_PENDING") == 0 || strcmp(command, "AUTHORIZED") == 0
      || strcmp(command, "UNAUTHORIZED") == 0 || strcmp(command, "DENIED") == 0
      || strcmp(command, "BUSY") == 0 || strcmp(command, "ERROR") == 0;
}

bool isRequestId(const char* requestId) {
  if (strlen(requestId) != 16) {
    return false;
  }
  for (size_t i = 0; i < 16; i++) {
    char value = requestId[i];
    if (!isDigit(value) && (value < 'A' || value > 'F')) {
      return false;
    }
  }
  return true;
}

void handleLine(char* line, bool fromPi) {
  char* start = line;
  while (*start == ' ' || *start == '\t') start++;
  size_t length = strlen(start);
  while (length > 0 && (start[length - 1] == ' ' || start[length - 1] == '\t')) {
    start[--length] = '\0';
  }
  for (size_t i = 0; i < length; i++) {
    start[i] = toupper(static_cast<unsigned char>(start[i]));
  }
  if (length == 0) {
    return;
  }

  if (strcmp(start, "STATUS") == 0) {
    // Polled every 3 s by the Pi: only log it when typed on USB
    sendControllerState(!fromPi);

  } else if (strcmp(start, "START") == 0 || strcmp(start, "ON") == 0) {
    engineOn();

  } else if (strcmp(start, "STOP") == 0 || strcmp(start, "OFF") == 0) {
    cancelPendingAuth("manual STOP");
    autoIgnitionPending = false;
    engineOff();
    // Someone still standing there shouldn't immediately get another scan
    disarmSensor();

  } else if (strcmp(start, "LOCK") == 0 || strcmp(start, "SECURE") == 0) {
    // SECURE is what the Pi sends for the phone's Lock button
    cancelPendingAuth("manual LOCK");
    autoIgnitionPending = false;
    engineOff();
    lockCar();
    disarmSensor();

  } else if (strcmp(start, "UNLOCK") == 0) {
    cancelPendingAuth("manual UNLOCK");
    autoIgnitionPending = false;
    unlockCar();
    disarmSensor();

  } else if (strncmp(start, "JOG ", 4) == 0) {
    // Calibration only (USB): nudge the shaft without changing lock state.
    // 4096 steps = one turn; positive/negative turns opposite ways.
    if (fromPi) {
      return;
    }
    if (stepperMoving) {
      Serial.println("Stepper is moving; try again when it stops");
      return;
    }
    long steps = atol(start + 4);
    if (steps == 0 || steps > 4096 || steps < -4096) {
      Serial.println("Use: JOG <steps>, -4096..4096, not 0 (1024 = 90 deg)");
      return;
    }
    Serial.print("Jogging ");
    Serial.print(steps);
    Serial.println(" steps");
    jogging = true;
    stepperMoving = true;
    lockMotor.move(steps);

  } else {
    char* separator = strchr(start, ' ');
    if (separator != nullptr) {
      *separator = '\0';
    }
    if (!isAuthReplyCommand(start)) {
      Serial.println("Unknown command. Use: LOCK, UNLOCK, ON, OFF, STATUS, JOG <steps>");
    } else if (!fromPi) {
      Serial.println("Ignored authentication reply: only the Pi link may send it");
    } else if (
      separator == nullptr
      || strchr(separator + 1, ' ') != nullptr
      || !isRequestId(separator + 1)
    ) {
      Serial.println("Ignored authentication reply: expected command plus request ID");
    } else {
      handleAuthReply(start, separator + 1);
    }
  }
}

// Collects one newline-terminated line without blocking; overlong lines are dropped
void readLines(Stream& port, char* buffer, size_t& length, bool& overflow, bool fromPi) {
  while (port.available()) {
    char value = port.read();
    if (value == '\r') {
      continue;
    }
    if (value == '\n') {
      buffer[length] = '\0';
      if (!overflow) {
        handleLine(buffer, fromPi);
      }
      length = 0;
      overflow = false;
    } else if (length < MAX_LINE_LENGTH) {
      buffer[length++] = value;
    } else {
      overflow = true;
    }
  }
}

void loop() {
  runStepper();
  checkEngineTimer();
  readLines(piLink, piLine, piLineLength, piLineOverflow, true);
  if (ALLOW_USB_COMMANDS) {
    readLines(Serial, usbLine, usbLineLength, usbLineOverflow, false);
  }
  pollSensor();
  checkAuthTimeout();
}
