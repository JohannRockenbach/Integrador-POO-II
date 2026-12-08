ALTER TABLE taller ADD COLUMN fecha_alta DATE;

-- ADR-014: los talleres que ya existen toman como fecha de alta la fecha límite
-- de inscripción menos un día, el único valor que cumple fecha de alta < fecha
-- límite de inscripción <= fecha de inicio sin inventar datos del taller.
UPDATE taller SET fecha_alta = DATEADD('DAY', -1, fecha_limite_inscripcion);

ALTER TABLE taller ALTER COLUMN fecha_alta SET NOT NULL;
