# Cómo usar `ejecutar.sh`

`ejecutar.sh` corre un skill de AIUP con Claude Code y deja constancia de lo que hizo:

- guarda la salida del agente y el registro de eventos de la corrida en `registro/`;
- hace un commit con lo que cambió el skill y su registro, con el comando en el mensaje (por ejemplo, `/implement UC-002`).

Todas las corridas de skills del integrador se hacen con este script.

## Preparación (una vez por equipo)

1. Tener instalados `git` y Claude Code (comando `claude`), y haber iniciado sesión: ejecuten `claude` una vez y sigan los pasos. En Windows, usen **Git Bash**. Para que el registro sea legible, instalen también `python`.
2. Tener el proyecto Talleres en el repositorio git del equipo. Si todavía no es un repositorio, créenlo con un primer commit del proyecto tal como lo recibieron:

   ```bash
   git init
   git add .
   git commit -m "Talleres: punto de partida"
   ```

3. Tener los skills en `.claude/skills/`, que es donde los busca Claude Code. Si el proyecto los trae en `.opencode/skills/`, cópienlos y commitéenlos:

   ```bash
   mkdir -p .claude
   cp -r .opencode/skills .claude/
   git add .claude/skills
   git commit -m "Agrega los skills para Claude Code"
   ```

4. Configurar los permisos. El script corre Claude Code en modo no interactivo (`claude -p`): no se puede aprobar nada sobre la marcha, así que lo que requiera aprobación se rechaza. Creen `.claude/settings.json` con lo que los skills necesitan, por ejemplo:

   ```json
   {
     "permissions": {
       "defaultMode": "acceptEdits",
       "allow": ["Bash(./mvnw *)"]
     }
   }
   ```

   `acceptEdits` permite crear y modificar archivos; cada regla de `allow` habilita un comando. Agreguen las que hagan falta y commiteen el archivo.

5. Copiar `ejecutar.sh` a la raíz del proyecto Talleres, junto a `pom.xml`.
6. Darle permiso de ejecución y commitearlo:

   ```bash
   chmod +x ejecutar.sh
   git add ejecutar.sh
   git commit -m "Agrega ejecutar.sh"
   ```

7. Verificar que cada integrante tenga configurado su nombre en git (`git config user.name`), porque el commit queda a su nombre.

## Uso

Desde la raíz del proyecto:

```bash
./ejecutar.sh implement UC-002
./ejecutar.sh spring-boot-test UC-002
./ejecutar.sh playwright-test TC-001
./ejecutar.sh use-case-spec UC-005
```

El primer argumento es el skill, sin la barra; el resto son sus argumentos. Cada corrida tarda entre uno y varios minutos.

Al terminar, el script muestra el final de la respuesta del agente, los archivos de registro y el commit creado.

### Antes de correr: commit de `docs/`

El script **no corre si hay cambios sin commit**. Así, el commit del skill tiene solo lo que hizo el skill. El flujo de cada cambio queda así:

```bash
# 1. Cambian la especificación o escriben la ADR (a mano o con un skill)
git add docs/
git commit -m "ADR-005: los paquetes se organizan por capa"

# 2. Corren el skill que genera el código
./ejecutar.sh implement UC-001

# 3. Revisan el diff del commit que creó el script
git show
```

### Si el agente hace una pregunta

A veces el agente termina con una pregunta; por ejemplo, si un caso de uso está en estado `Draft`. El script muestra cómo responderle en la misma sesión, con el identificador de esa sesión:

```bash
./ejecutar.sh --continuar <session_id> "Sí, el caso está aprobado; seguí."
```

La respuesta queda como una corrida más en `registro/`, con su propio commit.

La sesión se guarda en la computadora donde se corrió el skill, así que respondan desde esa misma máquina.

### Otro modelo

Por defecto se usa `sonnet`. Para usar otro, indiquen un alias o el nombre completo del modelo:

```bash
MODELO=opus ./ejecutar.sh implement UC-002
```

El modelo usado queda anotado en el registro y en el commit.

## Qué queda en el repositorio

```text
registro/
  001-implement-UC-001.txt     comando, modelo, horario, respuesta del agente y herramientas que usó
  001-implement-UC-001.jsonl   todos los eventos de la corrida, tal como los emitió Claude Code
  002-spring-boot-test-UC-001.txt
  ...
```

Y en `git log`, un commit por corrida:

```text
/spring-boot-test UC-001
/implement UC-001
ADR-005: los paquetes se organizan por capa
```

## Problemas comunes

| Mensaje o síntoma | Qué hacer |
|---|---|
| `Hay cambios sin commit` | Commiteen los cambios pendientes (o descártenlos) y vuelvan a correr. |
| `No se encuentra claude (Claude Code)` | Instalen Claude Code, o abran una terminal nueva para que quede en el `PATH`. |
| `No hay .claude/` | Corran el script desde la raíz del proyecto Talleres y revisen el paso 3 de la preparación. |
| El agente dice que no tiene permiso para editar o ejecutar algo | Agreguen el permiso en `.claude/settings.json` (paso 4), commiteen y vuelvan a correr. |
| El modelo no responde o da error | Revisen que la sesión de Claude Code esté iniciada, o prueben con otro modelo (`MODELO=...`). La corrida fallida queda registrada igual. |
| `(sin python: …)` en el registro | La corrida no falló: el detalle está en el `.jsonl`. Sin `python` el script tampoco muestra la sesión; búsquenla en ese archivo como `session_id`. |

No editen ni borren los archivos de `registro/`: son parte de la entrega.
