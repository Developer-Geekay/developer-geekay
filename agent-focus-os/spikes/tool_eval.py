"""Tool-calling accuracy and latency of an on-device model, run on the host CPU.

Usage: python tool_eval.py MODEL.litertlm [--out results.json]
No tool is ever executed; only the model's chosen call is compared with the expected one.
"""
import argparse
import json
import pathlib
import statistics
import time

import litert_lm
from litert_lm import interfaces


class Schema(interfaces.Tool):
    def __init__(self, spec):
        self.spec = spec

    def get_tool_description(self):
        return {"type": "function", "function": self.spec}

    def execute(self, param):
        return "ok"


def matches(expected, actual):
    for key, want in expected.items():
        got = actual.get(key)
        if isinstance(want, str):
            if want.lower() not in str(got).lower():
                return False
        elif got != want:
            return False
    return True


def main():
    p = argparse.ArgumentParser()
    p.add_argument("model")
    p.add_argument("--out")
    p.add_argument("--transcripts", help="speech_eval.py output: feed the model what was heard, not the text")
    p.add_argument("--audio-dir", type=pathlib.Path, help="give the model WAV files from speech_eval.py")
    a = p.parse_args()
    data = json.loads((pathlib.Path(__file__).parent.parent / "eval" / "commands.json").read_text())
    if a.transcripts:
        heard = {r["id"]: r["heard"] for r in json.loads(pathlib.Path(a.transcripts).read_text())["rows"]}
        for case in data["cases"]:
            case["text"] = heard[case["id"]]
    tools = [Schema(t) for t in data["tools"]]
    start = time.monotonic()
    rows = []
    audio = litert_lm.Backend.CPU() if a.audio_dir else None
    with litert_lm.Engine(a.model, backend=litert_lm.Backend.CPU(), audio_backend=audio) as engine:
        load_s = time.monotonic() - start
        for case in data["cases"]:
            with engine.create_conversation(
                    messages=[{"role": "system", "content": data["system"]}],
                    tools=tools, automatic_tool_calling=False) as chat:
                start = time.monotonic()
                message = case["text"]
                if a.audio_dir:
                    wav = str((a.audio_dir / f"{case['id']}.wav").resolve())
                    message = {"role": "user", "content": [{"type": "audio", "path": wav}]}
                reply = chat.send_message(message)
                seconds = time.monotonic() - start
            calls = [c["function"] for c in reply.get("tool_calls", [])]
            if case["tool"] is None:
                ok = not calls
            else:
                ok = (len(calls) == 1 and calls[0]["name"] == case["tool"]
                      and matches(case["args"], calls[0].get("arguments", {})))
            said = "".join(c.get("text", "") for c in reply.get("content", []) if isinstance(c, dict))
            rows.append({"id": case["id"], "ok": ok, "seconds": round(seconds, 2), "calls": calls, "said": said})
            print(f'{"PASS" if ok else "FAIL"} {case["id"]:14} {seconds:6.2f}s {calls or said[:90]}', flush=True)
    summary = {
        "passed": sum(r["ok"] for r in rows), "total": len(rows), "load_seconds": round(load_s, 2),
        "median_seconds": round(statistics.median(r["seconds"] for r in rows), 2),
        "max_seconds": max(r["seconds"] for r in rows),
    }
    print(json.dumps(summary))
    if a.out:
        pathlib.Path(a.out).write_text(json.dumps({"summary": summary, "rows": rows}, indent=1) + "\n")


if __name__ == "__main__":
    main()
