#!/usr/bin/env python3
"""Выводит хвост лога сборки как аннотацию check-run (::error::).

Использование: report_failure.py <лог-файл> [заголовок]
Текст перенаправляется в аннотации GitHub Actions — они читаются через API
даже там, где скачать сам лог невозможно.
"""
import io
import sys

def main():
    if len(sys.argv) < 2:
        print("usage: report_failure.py <log> [title]", file=sys.stderr)
        return 2
    path = sys.argv[1]
    title = sys.argv[2] if len(sys.argv) > 2 else "build failed"
    try:
        log = io.open(path, encoding="utf-8", errors="replace").read()
    except OSError as e:
        log = f"(лог {path} недоступен: {e})"
    tail = log[-6000:]
    # переносы строк в аннотации кодируются как %0A
    print("::error title=" + title + "::" + tail.replace("\n", "%0A"))
    return 0

if __name__ == "__main__":
    sys.exit(main())
