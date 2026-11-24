"""DAST local (caja gris) contra HOLS Activos en http://localhost:8091, al estilo del zap-baseline.
Solo contra nuestra propia app en local. Imprime cada control con PASA/FALLA y guarda dast.json."""
import base64
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request

B = "http://localhost:8091"
API = B + "/api/v1"
CLAVE = os.environ["CLAVE_SEED"]
res = []


def req(m, url, body=None, token=None, headers=None, raw=None):
    h = {"Content-Type": "application/json"} if (body is not None or raw is not None) else {}
    if token:
        h["Authorization"] = "Bearer " + token
    h.update(headers or {})
    data = raw if raw is not None else (None if body is None else json.dumps(body).encode())
    r = urllib.request.Request(url, data=data, method=m, headers=h)
    t = time.perf_counter()
    try:
        with urllib.request.urlopen(r, timeout=20) as x:
            return x.status, dict(x.headers), x.read().decode("utf-8", "replace"), time.perf_counter() - t
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers), e.read().decode("utf-8", "replace"), time.perf_counter() - t


class SinRedireccion(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k):
        return None


def status_sin_seguir(url):
    op = urllib.request.build_opener(SinRedireccion)
    try:
        return op.open(url, timeout=20).status
    except urllib.error.HTTPError as e:
        return e.code


def control(owasp, nombre, ok, evidencia):
    res.append({"owasp": owasp, "control": nombre, "resultado": "PASA" if ok else "FALLA", "evidencia": evidencia})
    print(f"[{'PASA ' if ok else 'FALLA'}] {owasp} {nombre} -> {evidencia}")


def login(correo, clave):
    s, h, b, t = req("POST", API + "/auth/login", {"email": correo, "password": clave})
    return s, (json.loads(b).get("token") if s == 200 else None), b, t


# 1. Cabeceras de seguridad (escaneo pasivo)
s, h, b, _ = req("GET", B + "/login")
hl = {k.lower(): v for k, v in h.items()}
csp = hl.get("content-security-policy", "(falta)")
control("A02", "CSP en las páginas web", "script-src 'self'" in csp, "Content-Security-Policy: " + csp[:55] + "…")
control("A02", "Anti-clickjacking (X-Frame-Options)", hl.get("x-frame-options") == "DENY",
        "X-Frame-Options: " + hl.get("x-frame-options", "(falta)"))
control("A02", "X-Content-Type-Options", hl.get("x-content-type-options") == "nosniff",
        "X-Content-Type-Options: " + hl.get("x-content-type-options", "(falta)"))
control("A02", "El servidor no revela su versión", "server" not in hl or "/" not in hl["server"],
        "Server: " + hl.get("server", "(no se envía)"))
ck = hl.get("set-cookie", "")
control("A02", "Cookie de sesión HttpOnly + SameSite", ("HttpOnly" in ck and "SameSite" in ck) or not ck,
        ("JSESSIONID; " + "; ".join(p.strip() for p in ck.split(";")[1:])) if ck else "sin cookie en /login")

# 2. Control de acceso sin token
rutas = ["/clientes", "/equipos", "/usuarios", "/asignaciones", "/auditoria", "/auth/yo"]
cods = {r: req("GET", API + r)[0] for r in rutas}
control("A01", "API sin token responde 401 en las 6 rutas", all(c == 401 for c in cods.values()),
        ", ".join(f"{r}={c}" for r, c in cods.items()))
s = status_sin_seguir(B + "/equipos")
control("A01", "Página web sin sesión redirige al login", s in (302, 401), f"GET /equipos -> {s}")
acts = {r: status_sin_seguir(B + r) for r in ["/actuator", "/actuator/env", "/actuator/heapdump"]}
control("A02", "Actuator no expuesto", all(c in (401, 403, 404, 302) for c in acts.values()),
        ", ".join(f"{r}={c}" for r, c in acts.items()))

# 3. Inyección SQL en el login
s, tok, b, _ = login("' OR '1'='1' --", "x")
control("A05", "Inyección SQL en el login (' OR '1'='1' --)", s != 200 and tok is None, f"HTTP {s}, sin token")
s, tok, b, _ = login("admin@hols.test' --", "x")
control("A05", "Inyección con comentario (admin@hols.test' --)", s != 200 and tok is None, f"HTTP {s}, sin token")

# 4. Enumeración de usuarios
s1, _, b1, t1 = login("coordinador@hols.test", "ClaveIncorrecta1")
s2, _, b2, t2 = login("noexiste@hols.test", "ClaveIncorrecta1")
m1 = json.loads(b1)["error"]["mensaje"]
m2 = json.loads(b2)["error"]["mensaje"]
control("A07", "Mismo mensaje y tiempo si el correo existe o no", m1 == m2 and abs(t1 - t2) < 0.25,
        f"'{m1}' · {t1 * 1000:.0f} ms vs {t2 * 1000:.0f} ms")

# 5. Token
s, tok_hols, b, _ = login("coordinador@hols.test", CLAVE)
exp = json.loads(b).get("expira_en_min")
control("A07", "Login correcto entrega JWT que vence", s == 200 and exp == 30, f"HTTP {s}, expira_en_min={exp}")
cab, carga, firma = tok_hols.split(".")
pad = lambda x: x + "=" * (-len(x) % 4)
c = json.loads(base64.urlsafe_b64decode(pad(carga)))
c["rol"] = "ADMINISTRADOR"
c["permisos"] = c["permisos"] + ["USUARIO_GESTIONAR"]
alterado = cab + "." + base64.urlsafe_b64encode(json.dumps(c).encode()).decode().rstrip("=") + "." + firma
s = req("GET", API + "/usuarios", token=alterado)[0]
control("A07", "Token con el rol cambiado a mano se rechaza", s == 401, f"GET /usuarios con rol ADMINISTRADOR falso -> {s}")
none = base64.urlsafe_b64encode(b'{"alg":"none","typ":"JWT"}').decode().rstrip("=") + "." + carga + "."
s = req("GET", API + "/clientes", token=none)[0]
control("A07", "Token sin firma (alg none) se rechaza", s == 401, f"GET /clientes -> {s}")

# 6. Control de acceso por rol y multiempresa (IDOR)
s = req("GET", API + "/usuarios", token=tok_hols)[0]
control("A01", "Coordinador no puede listar usuarios (solo admin)", s == 403, f"GET /usuarios como COORDINADOR -> {s}")
s, h, b, _ = req("GET", API + "/equipos?por_pagina=100", token=tok_hols)
mios = json.loads(b)
ids_mios = {e["id_equipo"] for e in mios["datos"]}
s, tok_andino, b, _ = login("admin@andino.test", CLAVE)
s, h, b, _ = req("GET", API + "/equipos?por_pagina=100", token=tok_andino)
ajenos = [e["id_equipo"] for e in json.loads(b)["datos"]] if s == 200 else []
prueba = [i for i in ajenos if i not in ids_mios][:5]
cods = [req("GET", f"{API}/equipos/{i}", token=tok_hols)[0] for i in prueba]
control("A01", "IDOR: cambiar el ID en la URL no muestra equipos de otra empresa",
        bool(prueba) and all(x == 404 for x in cods), f"{len(prueba)} equipos de otra empresa pedidos -> {cods}")

# 7. Inyección y XSS en el buscador (con sesión)
base = mios["total"]
s, h, b, _ = req("GET", API + "/equipos?q=" + urllib.parse.quote("' OR '1'='1"), token=tok_hols)
tot = json.loads(b).get("total") if s == 200 else None
control("A05", "Inyección SQL en el buscador de equipos", s == 400 or tot == 0,
        f"sin filtro: {base} equipos · con ' OR '1'='1: HTTP {s}, {tot} equipos")
s, h, b, _ = req("GET", API + "/equipos?q=" + urllib.parse.quote("<script>alert(1)</script>"), token=tok_hols)
control("A05", "XSS: la API responde JSON, no HTML ejecutable", "text/html" not in h.get("Content-Type", ""),
        f"HTTP {s}, Content-Type: {h.get('Content-Type')}")

# 8. Manejo de errores (A10)
s, h, b, _ = req("GET", API + "/equipos/abc", token=tok_hols)
control("A10", "ID inválido: 400 en JSON sin stack trace", s == 400 and "Exception" not in b and "at com." not in b,
        f"HTTP {s}: {b[:70]}")
s, h, b, _ = req("POST", API + "/auth/login", raw=b'{"email":')
control("A10", "JSON roto: no muestra detalles internos", s == 400 and "Exception" not in b, f"HTTP {s}: {b[:70]}")
s = req("TRACE", B + "/")[0]
control("A02", "Método TRACE deshabilitado", s in (400, 403, 405, 501), f"TRACE / -> {s}")

# 9. Fuerza bruta en vivo (al final: deja ese correo bloqueado 15 min en memoria)
cods = [login("gerente@hols.test", f"Diccionario{i}!")[0] for i in range(1, 6)]
s, tok, b, _ = login("gerente@hols.test", CLAVE)
det = json.loads(b).get("error", {})
control("A07", "Fuerza bruta: tras 5 fallos la clave correcta da 429", cods == [401] * 5 and s == 429 and tok is None,
        f"intentos 1-5: {cods} · 6.º con la clave correcta: {s} {det.get('codigo')} "
        f"({(det.get('detalle') or {}).get('minutos_restantes')} min)")

json.dump(res, open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "dast.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)
print(f"\n{sum(r['resultado'] == 'PASA' for r in res)}/{len(res)} controles pasan")
