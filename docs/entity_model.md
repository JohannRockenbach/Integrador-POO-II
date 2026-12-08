# Entity Model

## Entity Relationship Diagram

```mermaid
erDiagram
    TALLER ||--o{ INSCRIPCION : "recibe"
```

### TALLER

Actividad de extensión con nombre, fecha y cupo que recibe inscripciones.

| Attribute | Description | Data Type | Length/Precision | Validation Rules |
|-----------|-------------|-----------|------------------|------------------|
| id | Identificador único del taller | Long | 19 | Primary Key, Sequence |
| nombre | Nombre del taller | String | 100 | Not Null |
| fecha | Fecha de inicio del taller | Date | - | Not Null |
| fechaAlta | Fecha en que el bedel dio de alta el taller (columna fecha_alta); se usa para validar las fechas del alta | Date | - | Not Null |
| fechaLimiteInscripcion | Última fecha en que se admiten inscripciones (columna fecha_limite_inscripcion); cumple fecha de alta < fechaLimiteInscripcion <= fecha | Date | - | Not Null |
| cupo | Cantidad máxima de inscripciones vigentes | Integer | 10 | Not Null, Min: 1, Max: 100 |
| estado | Estado del taller (enum EstadoTaller); nace ABIERTO | String | 20 | Not Null, Values: ABIERTO, CERRADO |
| version | Versión para bloqueo optimista | Long | 19 | Not Null |

### INSCRIPCION

Vínculo entre un participante y un taller, vigente hasta su cancelación.

| Attribute | Description | Data Type | Length/Precision | Validation Rules |
|-----------|-------------|-----------|------------------|------------------|
| id | Identificador único de la inscripción | Long | 19 | Primary Key, Sequence |
| taller_id | Taller al que pertenece la inscripción | Long | 19 | Not Null, Foreign Key (TALLER.id) |
| nombre | Nombre del participante; admite solo letras (incluidas las acentuadas y la ñ), espacios, apóstrofos (recto o tipográfico) y guiones, con al menos una letra; se guarda sin espacios en los extremos, con un solo espacio entre palabras, y con la primera letra en mayúscula y el resto en minúscula en cada palabra y después de cada guion o apóstrofo (UC-002 BR-008, ADR-015) | String | 100 | Not Null |
| documento | Documento que identifica al participante; admite solo dígitos, entre 7 y 9, sin contar los espacios de los extremos (UC-002 BR-007, ADR-015) | String | 9 | Not Null |
| estado | Vigencia de la inscripción | String | 20 | Not Null, Values: VIGENTE, CANCELADA |

**Constraints:** La cantidad de inscripciones en estado VIGENTE de un taller no supera su cupo. El par taller y documento es único entre inscripciones en estado VIGENTE. Solo una inscripción en estado VIGENTE puede pasar a CANCELADA. La fecha límite de inscripción de un taller no supera su fecha de inicio (fechaLimiteInscripcion <= fecha) y es posterior a la fecha de alta. Se inscribe hasta la fecha límite de inscripción inclusive. Solo se cierra un taller con la inscripción abierta. Un taller cerrado no recibe inscripciones ni se reabre. Migración: los talleres que ya existen al migrar toman como fecha límite de inscripción su propia fecha de inicio y quedan en estado ABIERTO.
