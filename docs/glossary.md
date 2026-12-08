# Glossary — Talleres

| Term | Definition | Avoid |
|------|------------|-------|
| Bedel | Persona de bedelía que opera la aplicación. Es el único actor. | Usuario, Administrador |
| Taller | Actividad de extensión con nombre, fecha de inicio, fecha límite de inscripción y cupo que nace abierta y recibe inscripciones hasta que el bedel la cierra o vence su fecha límite. | Curso |
| Participante | Persona que se inscribe a un taller, identificada por nombre y documento. | Alumno, Cliente |
| Inscripción | Vínculo entre un participante y un taller. Es vigente hasta que se cancela; cancelada queda como constancia sin vigencia. | Anotación, Registro, Reserva |
| Cupo | Cantidad máxima de inscripciones vigentes que admite un taller. Entero mayor que cero y menor o igual que cien. | Capacidad, Vacante |
| Documento | Dato que identifica a un participante y distingue si la misma persona ya está vigente en el taller. | DNI, Cédula |
| Fecha de inicio | Día en que comienza el taller. Es el atributo `fecha` del taller. | Comienzo |
| Fecha de alta | Día en que el bedel da de alta el taller. Es la fecha actual del sistema y no se ingresa. | Fecha de creación |
| Fecha límite de inscripción | Último día, inclusive, en que se admiten inscripciones a un taller. Es posterior a la fecha de alta y no supera la fecha de inicio. | Vencimiento, Cierre |
| Inscripción abierta | Condición de un taller que admite inscripciones: está abierto y la fecha actual no supera su fecha límite de inscripción. | Habilitada |
| Taller cerrado | Taller cuya inscripción el bedel cerró antes de su fecha límite. No recibe inscripciones y no vuelve a abrirse. | Bloqueado, Cancelado |
| Cierre de la inscripción | Acción del bedel que pasa un taller de abierto a cerrado. No afecta a las inscripciones que el taller ya tiene. | Baja, Cancelación |
