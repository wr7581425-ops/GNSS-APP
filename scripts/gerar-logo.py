import sys
W="M122 231H150L273 465L360 310Q374 289 388 310L472 465L598 231H627L486 494Q472 514 458 494L374 341L287 494Q273 514 259 494Z"
A="M530 507L695 214Q710 193 725 214L918 543H886L805 401H668L687 369H787L710 243L568 507Z"
def marca(claro="#FFFFFF",azul="#1F6BFF",k=5,extra=1.0,mira=True):
    s=f'<g fill="none" stroke-linejoin="round" stroke-linecap="round" stroke-width="{k}">'
    s+=f'<path d="{W}" stroke="{claro}"/><path d="{A}" stroke="{azul}"/>'
    s+=f'<path d="M648 113A243 243 0 0 1 933 113M988 175A243 243 0 0 1 940 500" stroke="{azul}" stroke-width="{k*1.1}"/>'
    if mira: s+=f'<path d="M790 68V82M1006 309H1048" stroke="{azul}" stroke-width="{k*.7}"/><path d="M790 102V226M856 309H992" stroke="{azul}" stroke-width="{k*.4}" opacity=".6"/><circle cx="790" cy="42" r="{k*.7}" fill="{azul}" stroke="none"/>'
    # satelite
    t=k*.9
    s+=f'<g transform="translate(985 116) rotate(45)" stroke="{claro}" stroke-width="{t}"><rect x="-74" y="-11" width="42" height="22"/><rect x="32" y="-11" width="42" height="22"/><rect x="-9" y="-20" width="18" height="34" rx="9"/><path d="M-32 0H-9M9 0H32"/><path d="M0 14V34"/><path d="M-15 34Q0 48 15 34M0 42L-7 62L0 100L7 62Z" fill="{claro}"/></g>'
    if mira: s+=f'<g fill="{claro}" stroke="none"><path d="M629 109L632 150H626ZM629 211L632 176H626ZM590 163L616 160V166ZM670 163L642 160V166Z"/></g><circle cx="629" cy="163" r="11" stroke="{claro}" stroke-width="{k*.8}"/>'
    return s+'</g>'
def nome(claro="#FFFFFF",azul="#1F6BFF",k=9):
    # letras largas em traco; cada uma em caixa 0..90 de altura
    L=[("a",25,"M0 0L42 86L83 8L124 86L166 0"),("a",192,"M0 90L56 4L112 90M22 62H90"),
    ("c",376,"M92 2H20Q2 2 2 20V26Q2 44 20 44H74Q92 44 92 62V70Q92 88 74 88H2"),
    ("c",500,"M2 0V66Q2 88 24 88H72Q94 88 94 66V0"),("c",632,"M2 90V2H72Q92 2 92 22V32Q92 52 72 52H2M56 52L92 90"),
    ("c",750,"M0 0L52 88L104 0"),("c",884,"M88 2H2V88H88M2 45H82"),("c",990,"M0 0L52 48L104 0M52 48V90")]
    return f'<g fill="none" stroke-width="{k}" stroke-linejoin="round">'+"".join(f'<path transform="translate({x} 601)" d="{d}" stroke="{azul if c=="a" else claro}"/>' for c,x,d in L)+'</g>'
def svg(vb,c,w=None): 
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}">{c}</svg>'
def icone(r=112,borda=True):
    fundo='<defs><radialGradient id="g" cx=".5" cy=".35" r=".8"><stop offset="0" stop-color="#0D2147"/><stop offset="1" stop-color="#03060D"/></radialGradient></defs>'
    fundo+=f'<rect width="512" height="512" rx="{r}" fill="url(#g)"/>'
    if borda: fundo+=f'<rect x="9" y="9" width="494" height="494" rx="{r-9}" fill="none" stroke="#1F8BFF" stroke-width="8"/>'
    e=.44 if r<200 else .41
    ox=256-585*e; oy=256-(293*e)
    return svg("0 0 512 512",fundo+f'<g transform="translate({ox:.1f} {oy:.1f}) scale({e})">{marca(azul="#2F8BFF",k=17,mira=False)}</g>')
o=sys.argv[1]
F={"logo_WA_Survey":svg("0 20 1120 700",marca()+nome()),
"logo_WA_Survey_fundo_claro":svg("0 20 1120 700",marca("#0A1424","#0B57E0")+nome("#0A1424","#0B57E0")),
"icone_WA_Survey":icone(),"icone_redondo":icone(256),
"nome":svg("20 594 1080 104",nome(k=12))}
for n,s in F.items(): open(f"{o}/{n}.svg","w").write(s)
