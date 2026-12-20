#!/usr/bin/env python3
"""YEC/1 Python CLI： kat | seal <文本> | open <信封> | window"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from yec_py import CROSS, ReplayWindow, YecError, kat, open_env, seal


def main():
    cmd = sys.argv[1] if len(sys.argv) > 1 else ""
    try:
        if cmd == "kat":
            print(json.dumps(kat(), ensure_ascii=False, separators=(",", ":")))
        elif cmd == "seal":
            plain = sys.argv[2] if len(sys.argv) > 2 else CROSS["plain"]
            print(seal(CROSS["secret"], CROSS["from"], CROSS["to"], plain,
                       epoch=CROSS["epoch"], seq=CROSS["seq"], purpose=CROSS["purpose"],
                       salt=CROSS["salt"], iv=CROSS["iv"]))
        elif cmd == "open":
            if len(sys.argv) < 3:
                return 1
            p, _, _, _, _ = open_env(sys.argv[2], CROSS["secret"],
                                     CROSS["to"], CROSS["from"], CROSS["purpose"])
            print(p)
        elif cmd == "window":
            w = ReplayWindow()
            ok = True
            for s in (3003, 3001, 3002):
                ok &= w.accept("py-window", s) and w.commit("py-window", s)
            ok &= not w.accept("py-window", 3001)
            ok &= not w.accept("py-window", 2903)
            ok &= w.accept("py-window", 3067)
            print(json.dumps({"lang": "python", "window": bool(ok),
                              "sessions": w.sessions()}, separators=(",", ":")))
            return 0 if ok else 1
        else:
            return 1
    except YecError as e:
        print("YEC Python 失败：" + str(e), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
