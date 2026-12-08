# Talleres — Proyecto integrador de POO II

Aplicación web de inscripción a talleres de extensión. El único actor es el bedel: da de alta un
taller, inscribe participantes, cancela una inscripción, consulta los inscriptos, cierra la
inscripción de un taller y edita un taller. No hay usuarios, contraseñas, roles ni inicio de sesión.

El proyecto parte de `talleres_clase`, la aplicación desarrollada en clase. El integrador mejora su
diseño y la amplía: reorganiza el código en capas, construye una red de pruebas, corrige los
problemas de diseño conocidos, agrega la fecha límite de inscripción e implementa extensiones.

Todo el trabajo se hace con AIUP sobre `docs/`, que es la fuente de verdad: primero se modifica la
especificación o se escribe la ADR que corresponde, y después se generan el código y las pruebas
con los skills de `.claude/skills/`. Las corridas se hacen con `ejecutar.sh` (ver `ejecutar.md`).

Tecnologías: Java 21, Spring Boot, JTE, Spring Data JPA, Flyway y H2 en memoria.

## Cómo correrlo

```bash
./mvnw spring-boot:run
```

La aplicación queda en <http://localhost:8080>. La base es H2 en memoria: los datos se pierden al
detenerla y Flyway recrea el esquema en cada arranque.

## Cómo probarlo

```bash
./mvnw verify
```

Ejecuta todas las pruebas juntas:

- `*Test` (surefire): pruebas unitarias del dominio, pruebas de servidor con MockMvc, la prueba de
  concurrencia real (dos hilos y una `CyclicBarrier`) y las reglas de arquitectura con ArchUnit.
- `*IT` (failsafe): pruebas de navegador con Playwright.

Las pruebas que dependen de la fecha usan un reloj fijo (`RelojFijo`) inyectado como `Clock`. Cada
clase limpia los datos antes de empezar (primero inscripciones, después talleres), así que no
dependen del orden. Las reglas de la sección «Pruebas» están en `AGENTS.md`.

## Casos de uso

| Caso | Descripción |
|---|---|
| UC-001 | Dar de alta un taller |
| UC-002 | Inscribir un participante |
| UC-003 | Cancelar una inscripción |
| UC-004 | Consultar los inscriptos de un taller |
| UC-005 | Cerrar la inscripción de un taller (extensión obligatoria) |
| UC-006 | Editar un taller (extensión opcional) |
| UC-007 | Consultar el resumen de talleres en la portada |

Las especificaciones están en `docs/use_cases/`, junto con `docs/vision.md`, `docs/requirements.md`,
`docs/entity_model.md`, `docs/glossary.md` y el diagrama `docs/use_cases.puml`.

## Estructura del código

El código se organiza en paquetes por capa bajo `edu.unam.talleres`, sin subpaquetes por caso de
uso (ADR-005):

| Paquete | Contenido |
|---|---|
| `controlador` | los `@Controller`; usan `servicio` y `dto` |
| `servicio` | los `@Service`; usan `modelo`, `repositorio` y `dto` |
| `modelo` | entidades JPA, estados y excepciones del dominio |
| `repositorio` | interfaces `JpaRepository` |
| `dto` | records que viajan entre capas y hacia las plantillas |

Las plantillas JTE están en `src/main/jte/<caso>/` y las migraciones Flyway (V001 a V005) en
`src/main/resources/db/migration/`. `ArquitecturaTest` hace cumplir las dependencias entre capas.

## Extensiones elegidas

- **Cerrar la inscripción de un taller (UC-005, obligatoria).** El bedel cierra un taller antes de
  su fecha límite y deja de ofrecerse al inscribir. Agrega el estado del taller (`ABIERTO` o
  `CERRADO`), la migración V004, el destino de la barra lateral (ADR-012) y el flujo alternativo A6
  de UC-002.
- **Editar un taller (UC-006, optativa).** El bedel modifica los datos de un taller existente.
  Agrega el destino de la barra lateral (ADR-013) y persiste la fecha de alta, con la migración V005
  (ADR-014).

## Decisiones de diseño

Los patrones de diseño, los principios SOLID y GRASP y los diagramas de clases están en
[`DISENO.md`](DISENO.md).

Cada decisión está en `docs/adr/`:

| ADR | Decisión |
|---|---|
| 001 | La transacción se declara en el servicio de aplicación |
| 002 | El dominio es rico: las reglas de negocio viven en las entidades |
| 003 | El control de concurrencia es optimista |
| 004 | Toda pantalla usa el marco compartido |
| 005 | El código se organiza en paquetes por capa |
| 006 | La consulta devuelve `Optional` cuando el taller no existe |
| 007 | El estado de la inscripción es un enum |
| 008 | El conflicto de concurrencia es una excepción del dominio que traduce el servicio |
| 009 | El conflicto se traduce al volver de la transacción, porque la versión se controla en el commit |
| 010 | La fecha actual sale de un `Clock` inyectado |
| 011 | El estado del taller es un enum |
| 012 | La barra lateral suma el destino para cerrar la inscripción |
| 013 | La barra lateral suma el destino para editar un taller |
| 014 | La fecha de alta del taller se persiste |
| 015 | La entidad valida y normaliza los datos del participante |
| 016 | La barra lateral lleva íconos de Bootstrap Icons |
| 017 | Estilo visual propio sobre Bootstrap |
| 018 | La portada muestra el resumen de talleres |

La ADR-008 quedó reemplazada por la ADR-009: su premisa (que el `flush` dispara el control de
versión) era falsa, y lo demostró la prueba de concurrencia real.

## Trazabilidad

- `registro/` guarda, por cada corrida de un skill, la salida del agente (`.txt`) y la sesión
  exportada (`.jsonl` o `.export.json`), numeradas en orden.
- Cada corrida va en su propio commit, con el comando en el mensaje (por ejemplo `/implement UC-002`),
  y los cambios de `docs/` que la originan van en un commit anterior.
