# El problema

En la facultad, la inscripción a los talleres de extensión se anota en papel o en planillas sueltas. Se supera el cupo, la misma persona queda anotada dos veces y nadie sabe con certeza quién sigue inscripto. El resultado es tiempo perdido en la bedelía y talleres que arrancan con la lista mal armada.

# La visión

Se propone una aplicación web simple que registre cada taller y cada inscripción, y que impida superar el cupo o anotar dos veces a la misma persona. Dar de alta un taller, editarlo, inscribir, cancelar, cerrar la inscripción y consultar la lista debe poder hacerse desde la bedelía, sin planillas.

# Quiénes participan

La aplicación la usa la bedelía, abierta en esa máquina. Hay un solo actor, el bedel. No hay usuarios, contraseñas, roles ni inicio de sesión.

- **Bedel**: da de alta un taller, edita un taller, inscribe a un participante, cancela una inscripción vigente, cierra la inscripción de un taller y consulta los inscriptos de un taller.

# Los talleres

Cada taller tiene nombre, fecha de inicio, fecha límite de inscripción y cupo. El cupo es un entero mayor que cero. La fecha de alta es anterior a la fecha límite, y la fecha límite no supera la fecha de inicio. Al darlo de alta, el taller nace abierto y puede recibir inscripciones hasta su fecha límite, inclusive.

# La inscripción

El bedel inscribe a un participante, con nombre y documento, en un taller con la inscripción abierta que todavía tiene lugar.

Reglas:

- No se inscribe si las inscripciones vigentes ya cubren el cupo.
- La misma persona no queda dos veces vigente en el mismo taller. La persona se reconoce por el documento.

# La cancelación

El bedel cancela una inscripción vigente. El lugar vuelve al cupo. La inscripción no se borra: queda registro de que existió y deja de estar vigente. Solo se puede cancelar una inscripción vigente.

# La consulta

El bedel consulta los inscriptos de un taller para saber quién sigue vigente.

# El cierre de la inscripción

El bedel cierra la inscripción de un taller antes de su fecha límite, por ejemplo cuando ya no quiere recibir más participantes. Un taller cerrado no recibe inscripciones y no vuelve a abrirse. Las inscripciones que ya tiene siguen vigentes: se pueden cancelar y consultar como siempre. Solo se cierra un taller que todavía tiene la inscripción abierta.

# La edición del taller

El bedel corrige el nombre, la fecha de inicio, la fecha límite de inscripción o el cupo de un taller que se cargó con error. Al guardar se vuelven a validar las reglas del alta. El cupo no puede quedar por debajo de la cantidad de inscripciones vigentes, porque el taller ya no tendría lugar para quienes están anotados.

# El resumen de la portada

Al abrir la aplicación, el bedel ve cuántos talleres tienen la inscripción abierta, cuántas inscripciones vigentes hay y cuántos talleres están por cerrar. Un taller cierra pronto cuando tiene la inscripción abierta y faltan cinco días o menos para su fecha límite. Debajo ve la lista de todos los talleres con su fecha límite, los lugares ocupados sobre el cupo y su estado: abierto, cierra pronto o cerrado.
