"""Live battery percentage from the Waveshare UPS HAT (E) for /api/status.

Reads the same I2C registers as ~/UPS_HAT_E/ups.py (address 0x2d, register
0x20, bytes 4-5 = percent). The value is kept in memory only; the phone already
polls /api/status every 1.5 s, so reading it adds no extra requests.
"""

from __future__ import annotations

import threading
import time

UPS_I2C_BUS = 1
UPS_I2C_ADDRESS = 0x2D
BATTERY_REGISTER = 0x20
READ_INTERVAL_SECONDS = 2.0
FAILURES_BEFORE_UNKNOWN = 3

_lock = threading.Lock()
_thread: threading.Thread | None = None
_percent: int | None = None


def start() -> None:
    """Start the background reader once; later calls do nothing."""
    global _thread
    with _lock:
        if _thread is not None:
            return
        _thread = threading.Thread(target=_run, name="ups-battery", daemon=True)
        _thread.start()


def is_active() -> bool:
    return _thread is not None


def reported_percent() -> int | None:
    """Latest battery percent, or None when the UPS HAT can't be read."""
    with _lock:
        return _percent


def _read_percent(bus) -> int:
    data = bus.read_i2c_block_data(UPS_I2C_ADDRESS, BATTERY_REGISTER, 12)
    return max(0, min(100, int(data[4] | data[5] << 8)))


def _set_percent(value: int | None) -> None:
    global _percent
    with _lock:
        _percent = value


def _run() -> None:
    bus = None
    failures = 0
    warned = False
    while True:
        try:
            if bus is None:
                import smbus

                bus = smbus.SMBus(UPS_I2C_BUS)
            _set_percent(_read_percent(bus))
            failures = 0
            warned = False
        except Exception as error:  # HAT missing, I2C error, smbus not installed
            failures += 1
            bus = None
            if not warned:
                print(f"WARNING: UPS battery read failed: {error}", flush=True)
                warned = True
            if failures >= FAILURES_BEFORE_UNKNOWN:
                _set_percent(None)
        time.sleep(READ_INTERVAL_SECONDS)
