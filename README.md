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
