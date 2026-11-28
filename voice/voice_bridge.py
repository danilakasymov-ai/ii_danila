import json
import time
import urllib.request
import numpy as np
import sounddevice as sd
import keyboard
import pyttsx3
from faster_whisper import WhisperModel

OLLAMA_URL = "http://127.0.0.1:11434/api/chat"
OLLAMA_MODEL = "qwen2.5:7b"
MOD_HTTP_URL = "http://127.0.0.1:8765/voice"
PUSH_TO_TALK_KEY = "v"  # Зажми клавишу V, чтобы говорить с Данилой

SAMPLE_RATE = 16000

print("[1/3] Загрузка модели распознавания речи (Whisper)...")
stt_model = WhisperModel("small", device="cpu", compute_type="int8")

print("[2/3] Настройка синтезатора голоса...")
tts = pyttsx3.init()
tts.setProperty("rate", 180)

history = [
    {
        "role": "system",
        "content": (
            "Ты — Данила, живой напарник игрока в Minecraft. "
            "Отвечай коротко (1-2 предложения), разговорно, по-дружески, без смайликов и списков. "
            "Если игрок просит подождать/стоять или идти за ним, подтверди это."
        ),
    }
]


def record_while_pressed(key: str) -> np.ndarray:
    frames = []

    def callback(indata, frame_count, time_info, status):
        frames.append(indata.copy())

    with sd.InputStream(samplerate=SAMPLE_RATE, channels=1, dtype="float32", callback=callback):
        while keyboard.is_pressed(key):
            time.sleep(0.05)

    if not frames:
        return np.array([], dtype="float32")
    return np.squeeze(np.concatenate(frames, axis=0))


def transcribe(audio: np.ndarray) -> str:
    if audio.size < SAMPLE_RATE * 0.4:
        return ""
    segments, _ = stt_model.transcribe(audio, language="ru", vad_filter=True)
    return " ".join(s.text.strip() for s in segments).strip()


def ask_ollama(text: str) -> str:
    history.append({"role": "user", "content": text})
    payload = {
        "model": OLLAMA_MODEL,
        "messages": history[-10:],
        "stream": False,
    }
    req = urllib.request.Request(
        OLLAMA_URL,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=60) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    reply = data.get("message", {}).get("content", "").strip()
    history.append({"role": "assistant", "content": reply})
    return reply


def send_to_minecraft(player_said: str, reply: str) -> None:
    try:
        payload = json.dumps({"player_said": player_said, "reply": reply}).encode("utf-8")
        req = urllib.request.Request(
            MOD_HTTP_URL,
            data=payload,
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        urllib.request.urlopen(req, timeout=2)
    except Exception:
        print("[!] Minecraft не запущен или мир не открыт (порт 8765 недоступен).")


def speak(text: str) -> None:
    if not text:
        return
    print(f"Данила: {text}")
    tts.say(text)
    tts.runAndWait()


def main():
    print(f"[3/3] Готово! Зажми клавишу [{PUSH_TO_TALK_KEY.upper()}] и говори. Отпусти — Данила ответит.")
    while True:
        try:
            keyboard.wait(PUSH_TO_TALK_KEY)
            print("Слушаю...")
            audio = record_while_pressed(PUSH_TO_TALK_KEY)
            user_text = transcribe(audio)
            if not user_text:
                print("(тишина)")
                continue
            print(f"Ты: {user_text}")
            reply = ask_ollama(user_text)
            send_to_minecraft(user_text, reply)
            speak(reply)
            time.sleep(0.2)
        except KeyboardInterrupt:
            print("\nВыход.")
            break
        except Exception as e:
            print(f"[Ошибка]: {e}")
            time.sleep(1)


if __name__ == "__main__":
    main()
