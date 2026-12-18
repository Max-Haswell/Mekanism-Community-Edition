#!/usr/bin/env python3
"""Выводит диагностику падения сборки как аннотацию check-run (::error::).

Использование: report_failure.py <лог-файл> [заголовок]

Извлекает из лога Gradle секцию "FAILURE: ... * What went wrong:" (самое
важное), при её отсутствии — хвост лога. Аннотации читаются через API
GitHub там, где скачать сам лог невозможно.
"""
import io
import re
import sys

def extract(log):
    # 0) полный вывод javac (самое важное при Compilation failed)
    m0 = re.search(r"(?m)^> Task :compileJava.*$", log)
    m1 = re.search(r"(?m)^FAILURE:", log)
    if m0 and m1 and "error:" in log[m0.start():m1.start()]:
        body = log[m0.start():m1.start()]
        # лимит сообщения аннотации — 64000 символов
        return body[:62000]
    javac = [l for l in log.splitlines() if "error:" in l or " errors" in l]
    if javac:
        # + ближайший контекст: сама строка задачи и соседние строки с файлами
        lines = log.splitlines()
        out = []
        for i, l in enumerate(lines):
            if "error:" in l:
                out.extend(lines[max(0, i - 1):min(len(lines), i + 3)])
        body = "Ошибки javac:\n" + "\n".join(out)
        m = re.search(r"FAILURE:.*?\n\s*\* What went wrong:\n(.*?)(?:\n\s*\* Try:|\n\s*\* Exception is:|\Z)", log, re.S)
        if m:
            body += "\n\nFAILURE:\n" + m.group(1).strip()
        return body[:62000]
    # 1) штатная секция ошибки Gradle
    m = re.search(r"FAILURE:.*?\n\s*\* What went wrong:\n(.*?)(?:\n\s*\* Try:|\n\s*\* Exception is:|\Z)", log, re.S)
    if m:
        head = "FAILURE (что пошло не так):\n" + m.group(1).strip()
        # + немного контекста вокруг самого исключения из-за Caused by
        caused = re.findall(r"(?m)^(?:Caused by:|\w+Exception|Error).{0,500}$", log)
        if caused:
            head += "\n\nИсключения:\n" + "\n".join(dict.fromkeys(caused))
        return head[:12000]
    # 2) первое исключение
    m = re.search(r"(?m)^(?:Caused by: .{0,400}|\S*(?:Exception|Error):.{0,400})$", log)
    if m:
        return log[m.start():m.start() + 8000]
    # 3) fallback — хвост
    return log[-4000:]

def main():
    if len(sys.argv) < 2:
        print("usage: report_failure.py <log> [title]", file=sys.stderr)
        return 2
    path = sys.argv[1]
    title = sys.argv[2] if len(sys.argv) > 2 else "build failed"
    try:
        log = io.open(path, encoding="utf-8", errors="replace").read()
    except OSError as e:
        log = "(лог %s недоступен: %s)" % (path, e)
    body = extract(log)
    print("::error title=" + title + "::" + body.replace("\n", "%0A"))
    return 0

if __name__ == "__main__":
    sys.exit(main())
