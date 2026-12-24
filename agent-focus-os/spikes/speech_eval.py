"""Round trip on the host CPU: synthesise each eval command, transcribe it, report word errors and speed.

Usage: python speech_eval.py STT_DIR TTS_DIR --out transcripts.json
Synthetic, noise-free speech: an optimistic bound, not a substitute for recordings from a real microphone.
"""
import argparse
import json
import pathlib
import re
import time

import numpy as np
import sherpa_onnx

NUMBERS = {"5550100": "five five five zero one zero zero"}


def words(text):
    return re.sub(r"[^a-z0-9 ]", "", text.lower().replace("-", " ")).split()


def distance(a, b):
    row = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        prev, row[0] = row[0], i
        for j, y in enumerate(b, 1):
            prev, row[j] = row[j], min(row[j] + 1, row[j - 1] + 1, prev + (x != y))
    return row[-1]


def main():
    p = argparse.ArgumentParser()
    p.add_argument("stt_dir", type=pathlib.Path)
    p.add_argument("tts_dir", type=pathlib.Path)
    p.add_argument("--out", required=True)
    p.add_argument("--wav-dir", type=pathlib.Path, help="also save each sentence as a WAV file")
    a = p.parse_args()
    root = pathlib.Path(__file__).parent.parent
    cases = json.loads((root / "eval" / "commands.json").read_text())["cases"]
    tts = sherpa_onnx.OfflineTts(sherpa_onnx.OfflineTtsConfig(model=sherpa_onnx.OfflineTtsModelConfig(
        vits=sherpa_onnx.OfflineTtsVitsModelConfig(
            model=str(a.tts_dir / "en_US-amy-low.onnx"), tokens=str(a.tts_dir / "tokens.txt"),
            data_dir=str(a.tts_dir / "espeak-ng-data")), num_threads=2)))
    part = lambda name: str(next(a.stt_dir.glob(f"{name}-*.int8.onnx")))
    stt = sherpa_onnx.OnlineRecognizer.from_transducer(
        tokens=str(a.stt_dir / "tokens.txt"), encoder=part("encoder"), decoder=part("decoder"),
        joiner=part("joiner"), num_threads=2)
    rows, errors, total, tts_s, stt_s, audio_s = [], 0, 0, 0.0, 0.0, 0.0
    for case in cases:
        spoken = case["text"]
        for digits, said in NUMBERS.items():
            spoken = spoken.replace(digits, said)
        start = time.monotonic()
        audio = tts.generate(spoken)
        tts_s += time.monotonic() - start
        if a.wav_dir:
            a.wav_dir.mkdir(parents=True, exist_ok=True)
            sherpa_onnx.write_wave(str(a.wav_dir / f"{case['id']}.wav"), audio.samples, audio.sample_rate)
        stream = stt.create_stream()
        start = time.monotonic()
        stream.accept_waveform(audio.sample_rate, np.zeros(audio.sample_rate, dtype=np.float32))  # lead-in
        stream.accept_waveform(audio.sample_rate, np.array(audio.samples, dtype=np.float32))
        stream.accept_waveform(audio.sample_rate, np.zeros(audio.sample_rate, dtype=np.float32))
        stream.input_finished()
        while stt.is_ready(stream):
            stt.decode_stream(stream)
        stt_s += time.monotonic() - start
        audio_s += len(audio.samples) / audio.sample_rate
        heard = stt.get_result(stream).lower().strip()
        ref, hyp = words(spoken), words(heard)
        wrong = distance(ref, hyp)
        errors += wrong
        total += len(ref)
        rows.append({"id": case["id"], "said": spoken, "heard": heard, "word_errors": wrong})
    summary = {"word_error_rate": round(errors / total, 3), "stt_real_time_factor": round(stt_s / audio_s, 3),
               "tts_real_time_factor": round(tts_s / audio_s, 3),
               "exact_sentences": sum(r["word_errors"] == 0 for r in rows), "sentences": len(rows)}
    pathlib.Path(a.out).write_text(json.dumps({"summary": summary, "rows": rows}, indent=1) + "\n")
    for r in rows:
        if r["word_errors"]:
            print(f'{r["id"]:14} said: {r["said"]}\n{"":14} heard: {r["heard"]}')
    print(json.dumps(summary))


if __name__ == "__main__":
    main()
