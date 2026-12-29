#!/usr/bin/env python3
"""Desenha a logo e o ícone do WA Survey em SVG: receptor GNSS em cima do W e do A.
Uso: gerar-logo.py PASTA_DE_SAIDA"""
import sys
W = "M48 536H103L255 812L338 656Q352 632 366 656L447 812L590 536H636L461 868Q447 894 431 868L351 714L271 868Q256 894 241 868Z"
A = "M518 884L702 560Q718 536 734 560L923 884H870L834 808H668L692 768H822L713 606L567 884Z"
LETRAS = [(95, "M92 2H20Q2 2 2 20V26Q2 44 20 44H74Q92 44 92 62V70Q92 88 74 88H2"), (247, "M2 0V66Q2 88 24 88H76Q98 88 98 66V0"),
          (413, "M2 90V2H74Q94 2 94 22V32Q94 52 74 52H2M58 52L94 90"), (563, "M0 0L56 88L112 0"), (733, "M90 2H18Q2 2 2 18V72Q2 88 18 88H90M2 45H84"), (875, "M0 0L52 48L104 0M52 48V90")]


def cores(i, claro):
    f = "#0A1424" if claro else "#FFFFFF"
    return f"""<defs><linearGradient id="{i}w" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{f}"/><stop offset=".62" stop-color="{f}"/><stop offset="1" stop-color="{'#0B57E0' if claro else '#8CC8FF'}"/></linearGradient>
<linearGradient id="{i}a" x1=".2" y1="0" x2=".7" y2="1"><stop offset="0" stop-color="{'#2F8BFF' if claro else '#BFE1FF'}"/><stop offset=".5" stop-color="#2F9BFF"/><stop offset="1" stop-color="#0B6BFF"/></linearGradient>
<linearGradient id="{i}m" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#1E9BFF"/><stop offset=".25" stop-color="#7FD4FF"/><stop offset=".6" stop-color="#1784FF"/><stop offset="1" stop-color="#0B5CE8"/></linearGradient>
<linearGradient id="{i}d" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFFFFF"/><stop offset="1" stop-color="#C3CBD6"/></linearGradient>
<linearGradient id="{i}c" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#A3ABB6"/><stop offset="1" stop-color="#4A515C"/></linearGradient>
<radialGradient id="{i}b"><stop offset="0" stop-color="#1F7BFF" stop-opacity=".75"/><stop offset="1" stop-color="#1F7BFF" stop-opacity="0"/></radialGradient></defs>"""


def receptor(i, simples=False, claro=False):
    s = "" if claro else f'<ellipse cx="505" cy="250" rx="300" ry="185" fill="url(#{i}b)"/>'
    s += '<path d="M501 40L508 200H494Z" fill="#39A9FF"/>'
    s += f'<path d="M483 430H523V760H483Z" fill="url(#{i}m)"/>'
    s += '<path d="M424 398H586L574 444H436Z" fill="#20262F"/>'
    s += f'<path d="M321 288H689L685 340Q676 386 612 398H398Q334 386 325 340Z" fill="url(#{i}c)"/>'
    s += f'<path d="M321 276Q322 196 505 194Q688 196 689 276V296Q505 330 321 296Z" fill="url(#{i}d)"{' stroke="#7C8796" stroke-width="4"' if claro else ""}/>'
    s += f'<path d="M322 256Q505 292 688 256V{"280" if simples else "274"}Q505 {"318" if simples else "310"} 322 {"280" if simples else "274"}Z" fill="#0B6BFF"/>'
    s += '<rect x="418" y="318" width="174" height="60" rx="12" fill="#070B12"/>'
    if not simples:
        s += '<path d="M436 336L446 360L456 340L466 360L476 336M480 360L491 336L502 360" fill="none" stroke="#2F9BFF" stroke-width="5" stroke-linejoin="round"/>'
        s += "".join(f'<circle cx="{x}" cy="348" r="6" fill="#3DDC84"/>' for x in (528, 548, 568))
    return s


def letras(i, k, claro=False):
    dentro = "none" if claro else "#040A16"
    s = ""
    if not claro:  # brilho azul em volta, sem filtro (o celular desenha rápido)
        s += "".join(f'<path d="{W}{A}" fill="none" stroke="#1F7BFF" stroke-opacity="{o}" stroke-width="{k + e}" stroke-linejoin="round"/>' for e, o in ((44, .07), (28, .1), (14, .16)))
    s += f'<path d="{W}" fill="{"#FFFFFF" if claro else dentro}" stroke="url(#{i}w)" stroke-width="{k}" stroke-linejoin="round"/>'
    return s + f'<path d="{A}" fill="{dentro}" stroke="url(#{i}a)" stroke-width="{k}" stroke-linejoin="round"/>'


def orbita(claro):
    c, a = ("#0A1424" if claro else "#FFFFFF"), "#1F7BFF"
    return (f'<g fill="none" stroke="{a}" stroke-width="7" stroke-linecap="round"><path d="M868 253A285 285 0 0 1 872 712"/><path d="M948 483H1016"/></g>'
            f'<g transform="translate(895 150) rotate(45)" fill="none" stroke="{c}" stroke-width="8" stroke-linejoin="round"><rect x="-128" y="-17" width="64" height="34"/><rect x="64" y="-17" width="64" height="34"/><path d="M-64 0H-30M30 0H64"/><rect x="-27" y="-30" width="54" height="56" rx="8" fill="{c}"/>'
            f'<g stroke="{a}"><path d="M0 28V62M-46 72Q0 104 46 72"/><path d="M0 88V122" stroke-width="12" stroke-linecap="round"/></g></g>')


def nome(claro):
    c = "#0A1424" if claro else "#FFFFFF"
    s = f'<g fill="none" stroke="{c}" stroke-width="10.5" stroke-linejoin="round">' + "".join(f'<path transform="translate({x} 984) scale(1.24)" d="{d}"/>' for x, d in LETRAS) + "</g>"
    return s + f'<text x="549" y="1194" text-anchor="middle" textLength="884" font-family="Barlow,system-ui,sans-serif" font-weight="600" font-size="36" letter-spacing="3" fill="{c}">PRECISÃO <tspan fill="#1F7BFF">•</tspan> TECNOLOGIA <tspan fill="#1F7BFF">•</tspan> RESULTADOS</text>'


def svg(vb, c):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}">{c}</svg>'


def logo(claro=False):
    i = "lc" if claro else "lg"
    return svg("20 20 1040 1200", cores(i, claro) + receptor(i, claro=claro) + letras(i, 12, claro) + orbita(claro) + nome(claro))


def icone(r=112):
    """Versão simples: receptor maior e traço mais grosso, para continuar legível pequeno."""
    e = .47 if r < 200 else .42
    f = cores("ic", False) + '<defs><radialGradient id="icf" cx=".5" cy=".35" r=".8"><stop offset="0" stop-color="#0D2147"/><stop offset="1" stop-color="#03060D"/></radialGradient></defs>'
    f += f'<rect width="512" height="512" rx="{r}" fill="url(#icf)"/><rect x="9" y="9" width="494" height="494" rx="{r - 9}" fill="none" stroke="#1F8BFF" stroke-width="8"/>'
    x, y = 256 - 485 * e, (262 if r < 200 else 256) - 545 * e
    # receptor 1,35 vez maior que na logo, apoiado no mastro; a parte de cima do mastro e o facho ficam mais curtos
    rec = f'<g transform="translate(505 440) scale(1.35 1.25) translate(-505 -440)">{receptor("ic", True)}</g>'
    rec = rec.replace('M501 40L508 200H494Z', 'M499 130L511 200H491Z').replace('M483 430H523V760H483Z', 'M485 430H525V640H485Z')
    return svg("0 0 512 512", f + f'<g transform="translate({x:.1f} {y:.1f}) scale({e})">{rec}{letras("ic", 26)}</g>')


if __name__ == "__main__":
    o = sys.argv[1]
    for n, s in {"logo_WA_Survey": logo(), "logo_WA_Survey_fundo_claro": logo(True), "icone_WA_Survey": icone(), "icone_redondo": icone(256)}.items():
        open(f"{o}/{n}.svg", "w", encoding="utf-8").write(s)
