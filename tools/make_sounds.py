"""Generates the built-in SOS beep (Morse ... --- ...)."""
import math, struct, wave
RATE, UNIT = 22050, 0.12
pattern = "101010001110111011100010101000000"
with wave.open("app/src/main/res/raw/sos.wav", "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
    for bit in pattern:
        w.writeframes(b"".join(struct.pack("<h", int(30000 * math.sin(2 * math.pi * 1500 * i / RATE)) if bit == "1" else 0) for i in range(int(RATE * UNIT))))
