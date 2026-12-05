#!/usr/bin/env python3
"""Converte licenca.txt em licenca.rtf (o jpackage/WiX exige RTF para a tela de licenca). Uso: python3 gerar-licenca-rtf.py"""
from pathlib import Path

pasta = Path(__file__).resolve().parent
texto = (pasta / "licenca.txt").read_text(encoding="utf-8")


def escapar(s: str) -> str:
    saida = []
    for ch in s:
        if ch in "\\{}":
            saida.append("\\" + ch)
        elif ord(ch) < 128:
            saida.append(ch)
        else:
            saida.append("\\u%d?" % ord(ch))
    return "".join(saida)


linhas = texto.rstrip("\n").split("\n")
corpo = []
for i, linha in enumerate(linhas):
    if i == 0:
        corpo.append("{\\b\\fs28 " + escapar(linha) + "}\\par")
    elif linha[:2] in ("1.", "2.", "3.", "4.", "5."):
        corpo.append("\\par{\\b " + escapar(linha) + "}\\par")
    else:
        corpo.append(escapar(linha) + "\\par")
rtf = "{\\rtf1\\ansi\\ansicpg1252\\deff0{\\fonttbl{\\f0 Segoe UI;}}\\f0\\fs20\n" + "\n".join(corpo) + "\n}\n"
(pasta / "licenca.rtf").write_text(rtf, encoding="ascii")
print("licenca.rtf gerado")
