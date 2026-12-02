# Talleres — Proyecto integrador de POO II

Aplicación web de inscripción a talleres de extensión. El único actor es el bedel: da de alta un
taller, inscribe participantes, cancela una inscripción y consulta los inscriptos de un taller.
No hay usuarios, contraseñas, roles ni inicio de sesión.

El proyecto parte de `talleres_clase`, la aplicación desarrollada en clase. El integrador consiste
en mejorar su diseño y ampliarla: reorganizar el código en capas, construir una red de pruebas,
corregir los problemas de diseño conocidos, agregar la fecha límite de inscripción e implementar
una extensión.

Todo el trabajo se hace con AIUP sobre `docs/`, que es la fuente de verdad: primero se modifica la
especificación o se escribe la ADR que corresponde, y después se generan el código y las pruebas
con los skills. Las corridas se hacen con `ejecutar.sh`; ver `ejecutar.md`.

Tecnologías: Java 21, Spring Boot, JTE, Spring Data JPA, Flyway y H2 en memoria.

## Estructura del código

El código de producción se organiza en paquetes por capa bajo `edu.unam.talleres`, sin subpaquetes
por caso de uso (decisión en `docs/adr/ADR-005.md`):

| Paquete | Contenido |
|---|---|
| `controlador` | los `@Controller`; usan `servicio` y `dto` |
| `servicio` | los `@Service`; usan `modelo`, `repositorio` y `dto` |
| `modelo` | entidades JPA, estado y excepciones del dominio |
| `repositorio` | interfaces `JpaRepository` |
| `dto` | records que viajan entre capas y hacia las plantillas |

La reorganización avanza un caso de uso por vez. Ya están en capas UC-002 (inscribir) y UC-003
(cancelar). Quedan `alta` (UC-001) y `consultar` (UC-004); mientras tanto, esas clases siguen en
sus paquetes por caso de uso. Las plantillas JTE conservan su ruta (`src/main/jte/<caso>/`).
