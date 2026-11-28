#!/usr/bin/env bash
# Integrador de POO II: ejecuta un skill de AIUP con Claude Code, guarda el registro
# en registro/ y hace un commit con lo que cambió el skill.
#
# Uso (desde la raíz del proyecto):
#   ./ejecutar.sh implement UC-002            corre /implement UC-002
#   ./ejecutar.sh spring-boot-test UC-002     corre /spring-boot-test UC-002
#   ./ejecutar.sh --continuar <session_id> "Sí, el caso está aprobado"
#                                             responde a una pregunta del agente
#                                             en la misma sesión
# Otro modelo:
#   MODELO=sonnet ./ejecutar.sh implement UC-002
#   MODELO=opus ./ejecutar.sh implement UC-002

set -u
MODELO="${MODELO:-sonnet}"

if [ $# -lt 1 ]; then
  sed -n '2,13p' "$0" | sed 's/^# \{0,1\}//'
  exit 1
fi
if ! command -v claude >/dev/null 2>&1; then
  echo "No se encuentra claude (Claude Code). Instálenlo antes de seguir." >&2
  exit 1
fi
RAIZ="$(git rev-parse --show-toplevel 2>/dev/null)" || {
  echo "Este directorio no es un repositorio git." >&2
  exit 1
}
cd "$RAIZ" || exit 1
if [ ! -d .claude ]; then
  echo "No hay .claude/ en $RAIZ: corran el script desde el proyecto Talleres." >&2
  exit 1
fi
if [ -n "$(git status --porcelain)" ]; then
  echo "Hay cambios sin commit. Commiteen primero (por ejemplo, los cambios de docs/)" >&2
  echo "para que el commit del skill tenga solo lo que hizo el skill:" >&2
  git status --short >&2
  exit 1
fi

# Qué se ejecuta
if [ "$1" = "--continuar" ]; then
  [ $# -ge 3 ] || { echo "Uso: ./ejecutar.sh --continuar <session_id> \"respuesta\"" >&2; exit 1; }
  SESION_PREVIA="$2"; shift 2
  RESPUESTA="$*"
  DESCRIPCION="continuar $SESION_PREVIA: $RESPUESTA"
  ETIQUETA="continuar"
  OPCIONES_SESION=(--resume "$SESION_PREVIA")
  PROMPT="$RESPUESTA"
else
  SKILL="$1"; shift
  ARGS="$*"
  if [ -n "$ARGS" ]; then
    DESCRIPCION="/$SKILL $ARGS"
    ETIQUETA="$SKILL-$(printf '%s' "$ARGS" | tr -c 'A-Za-z0-9_-' '_' | cut -c1-40 | sed 's/_*$//')"
    PROMPT="/$SKILL $ARGS"
  else
    DESCRIPCION="/$SKILL"
    ETIQUETA="$SKILL"
    PROMPT="/$SKILL"
  fi
  OPCIONES_SESION=()
fi

# Nombre del registro: registro/NNN-etiqueta.*
mkdir -p registro
N=$(find registro -maxdepth 1 -name '[0-9][0-9][0-9]-*.txt' | wc -l)
NNN=$(printf '%03d' $((N + 1)))
BASE="registro/$NNN-${ETIQUETA%-}"
EVENTOS="$(mktemp)"

{
  echo "Comando: $DESCRIPCION"
  echo "Modelo: $MODELO"
  echo "Inicio: $(date '+%Y-%m-%d %H:%M:%S')"
} > "$BASE.txt"

echo "Ejecutando $DESCRIPCION con $MODELO (puede tardar varios minutos)..."
claude -p "$PROMPT" \
  --model "$MODELO" \
  --output-format stream-json \
  --verbose \
  "${OPCIONES_SESION[@]}" > "$EVENTOS"
CODIGO=$?
echo "Fin: $(date '+%Y-%m-%d %H:%M:%S')  código de salida: $CODIGO" >> "$BASE.txt"

# Texto legible: lo que dijo el agente y las herramientas que usó (si hay python).
PY="$(command -v python3 || command -v python || true)"
if [ -n "$PY" ]; then
  "$PY" - "$EVENTOS" >> "$BASE.txt" <<'EOF'
import json, sys
print()
for linea in open(sys.argv[1], encoding='utf-8'):
    linea = linea.strip()
    if not linea:
        continue
    try:
        ev = json.loads(linea)
    except ValueError:
        continue

    tipo = ev.get('type')
    if tipo == 'assistant':
        msg = ev.get('message') or {}
        for bloque in msg.get('content') or []:
            btype = bloque.get('type')
            if btype == 'text' and bloque.get('text'):
                print(bloque['text'].rstrip())
                print()
            elif btype == 'tool_use':
                inp = bloque.get('input') or {}
                detalle = inp.get('file_path') or inp.get('command') or inp.get('pattern') or ''
                print(f"[{bloque.get('name')}] {detalle}")
    elif tipo == 'result' and ev.get('result') and not ev.get('is_error'):
        # Si no hubo bloques assistant previos, aseguramos ver el resultado final
        pass
EOF
else
  echo "(sin python: el detalle está en $BASE.jsonl)" >> "$BASE.txt"
fi

SESION="$("$PY" - "$EVENTOS" 2>/dev/null <<'EOF' || true
import json, sys
for linea in open(sys.argv[1], encoding='utf-8'):
    try:
        ev = json.loads(linea)
    except ValueError:
        continue
    sid = ev.get('session_id')
    if sid:
        print(sid)
        break
EOF
)"

if [ -n "$SESION" ]; then
  echo "Sesión: $SESION" >> "$BASE.txt"
fi

# Guardamos el log crudo de eventos JSONL como respaldo de la sesión
cp "$EVENTOS" "$BASE.jsonl"
rm -f "$EVENTOS"

# Commit con lo que cambió el skill y su registro.
git add -A
if [ -n "$(git diff --cached --name-only -- . ':(exclude)registro')" ]; then
  RESUMEN="$DESCRIPCION"
else
  RESUMEN="$DESCRIPCION (sin cambios en el proyecto)"
fi
git commit -q -m "$RESUMEN" -m "Modelo: $MODELO
Sesión: ${SESION:-desconocida}
Registro: $BASE.txt"

echo
sed -n '/^$/,$p' "$BASE.txt" | grep -v '^\[' | tail -20
echo
echo "Registro: $BASE.txt"
echo "Sesión JSONL: $BASE.jsonl"
echo "Commit:   $(git log -1 --format='%h %s')"
if [ -n "$SESION" ]; then
  echo "Si el agente hizo una pregunta, respondan con:"
  echo "  ./ejecutar.sh --continuar $SESION \"respuesta\""
fi
exit $CODIGO