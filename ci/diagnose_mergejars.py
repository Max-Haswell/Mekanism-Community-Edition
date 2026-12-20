#!/usr/bin/env python3
"""Извлекает из лога `gradle :mergeJars --info` classpath javaexec и ошибку.

Печатает аннотации ::notice:: (видны в check-runs API), чтобы диагностика
доступна без скачивания артефактов логов.
"""
import re
import sys


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: diagnose_mergejars.py <log>")
        return 2
    with open(sys.argv[1], encoding="utf-8", errors="replace") as fh:
        log = fh.read()

    notices = []

    # Командная строка javaexec: "Command: ... java ... -cp <classpath> Main ..."
    cmd_lines = [
        ln for ln in log.splitlines()
        if "Command:" in ln and "java" in ln.lower()
    ]
    if cmd_lines:
        cmd = cmd_lines[-1]
        # показываем classpath целиком (он в кавычках после -cp)
        m = re.search(r"'-cp'\s+'([^']+)'", cmd) or re.search(r"-cp\s+(\S+)", cmd)
        cp = m.group(1) if m else "(classpath не найден в команде)"
        has_asm = "asm" in cp.lower()
        has_guava = "guava" in cp.lower()
        has_sep = "separated" in cp.lower()
        notices.append(
            "javaexec classpath: separated=%s asm=%s guava=%s\n%s"
            % (has_sep, has_asm, has_guava, cp)
        )
        main_m = re.search(r"(com\.anatawa12\S+Main)", cmd)
        notices.append("main class: " + (main_m.group(1) if main_m else "?"))
    else:
        notices.append("строка Command javaexec не найдена в --info логе")

    # Дерево конфигурации separated (вторая часть диагностики идёт отдельной командой)
    tree_marks = [
        ln for ln in log.splitlines()
        if "separated" in ln or "asm" in ln.lower() or "guava" in ln.lower()
    ]
    if tree_marks:
        notices.append("упоминания в логе:\n" + "\n".join(tree_marks[:30]))

    # Ошибка
    err = [
        ln for ln in log.splitlines()
        if "ClassNotFound" in ln or "JNI error" in ln or "FAILED" in ln
        or "Execution failed" in ln
    ]
    if err:
        notices.append("ошибки:\n" + "\n".join(err[:20]))

    for i, n in enumerate(notices):
        print("::notice title=mergeJars diagnose %d::%s"
              % (i, n.replace("\n", " | ")[:3500]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
