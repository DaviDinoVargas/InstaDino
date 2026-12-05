#!/usr/bin/env python3
"""Gera os ícones do instalador (instadino.ico e desinstalar.ico) sem dependências externas.

Cada .ico contém imagens PNG de 16, 32, 48 e 256 px. O desenho é simples e provisório (não há arte final): quadrado
arredondado escuro com um disco em degradê violeta, a cor do aplicativo; o ícone do desinstalador troca o disco por um
anel cinza com um traço. Uso: python3 gerar-icones.py [pasta-de-saida]
"""
import math
import struct
import sys
import zlib
from pathlib import Path

TAMANHOS = (16, 32, 48, 256)
SUPER = 4  # supersampling para suavizar as bordas


def mistura(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def dentro_de_quadrado_arredondado(x, y, n, raio):
    cx = min(max(x, raio), n - 1 - raio)
    cy = min(max(y, raio), n - 1 - raio)
    return (x - cx) ** 2 + (y - cy) ** 2 <= raio ** 2


def pixel_instadino(x, y, n):
    """Cor RGBA do ponto (x, y) em coordenadas de uma imagem n x n (0..n)."""
    if not dentro_de_quadrado_arredondado(x, y, n, n * 0.22):
        return (0, 0, 0, 0)
    fundo = (17, 17, 25)
    c = n / 2
    d = math.hypot(x - c, y - c)
    r = n * 0.30
    if d <= r:
        t = min(max((x + y) / (2.0 * n) * 1.6 - 0.3, 0), 1)
        cor = mistura((139, 92, 246), (217, 70, 239), t)
        return (*cor, 255)
    return (*fundo, 255)


def pixel_desinstalar(x, y, n):
    if not dentro_de_quadrado_arredondado(x, y, n, n * 0.22):
        return (0, 0, 0, 0)
    fundo = (17, 17, 25)
    c = n / 2
    d = math.hypot(x - c, y - c)
    r = n * 0.30
    espessura = n * 0.07
    if abs(d - r) <= espessura / 2:
        return (156, 163, 175, 255)
    if abs(y - c) <= espessura / 2 and abs(x - c) <= r * 0.55:
        return (229, 231, 235, 255)
    return (*fundo, 255)


def renderizar(funcao, n):
    linhas = []
    for j in range(n):
        linha = bytearray([0])  # filtro "nenhum"
        for i in range(n):
            r = g = b = a = 0.0
            for sj in range(SUPER):
                for si in range(SUPER):
                    pr, pg, pb, pa = funcao(i + (si + 0.5) / SUPER, j + (sj + 0.5) / SUPER, n)
                    r += pr * pa
                    g += pg * pa
                    b += pb * pa
                    a += pa
            if a == 0:
                linha += bytes((0, 0, 0, 0))
            else:
                linha += bytes((round(r / a), round(g / a), round(b / a), round(a / (SUPER * SUPER))))
        linhas.append(bytes(linha))
    return b"".join(linhas)


def png(n, bruto):
    def bloco(tipo, dados):
        return struct.pack(">I", len(dados)) + tipo + dados + struct.pack(">I", zlib.crc32(tipo + dados) & 0xFFFFFFFF)
    cabecalho = struct.pack(">IIBBBBB", n, n, 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + bloco(b"IHDR", cabecalho) + bloco(b"IDAT", zlib.compress(bruto, 9)) + bloco(b"IEND", b"")


def ico(funcao):
    imagens = [(n, png(n, renderizar(funcao, n))) for n in TAMANHOS]
    cab = struct.pack("<HHH", 0, 1, len(imagens))
    deslocamento = 6 + 16 * len(imagens)
    entradas = b""
    dados = b""
    for n, p in imagens:
        entradas += struct.pack("<BBBBHHII", 0 if n >= 256 else n, 0 if n >= 256 else n, 0, 0, 1, 32, len(p), deslocamento + len(dados))
        dados += p
    return cab + entradas + dados, imagens[-1][1]


if __name__ == "__main__":
    saida = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent
    for nome, funcao in (("instadino", pixel_instadino), ("desinstalar", pixel_desinstalar)):
        conteudo, grande = ico(funcao)
        (saida / f"{nome}.ico").write_bytes(conteudo)
        (saida / f"{nome}-256.png.previa").write_bytes(grande)
        print(f"{nome}.ico: {len(conteudo)} bytes")
