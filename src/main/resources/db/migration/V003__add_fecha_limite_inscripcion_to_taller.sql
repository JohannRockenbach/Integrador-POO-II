ALTER TABLE taller ADD COLUMN fecha_limite_inscripcion DATE;

-- Los talleres que ya existen toman como fecha límite su propia fecha de inicio.
UPDATE taller SET fecha_limite_inscripcion = fecha;

ALTER TABLE taller ALTER COLUMN fecha_limite_inscripcion SET NOT NULL;

ALTER TABLE taller ADD CONSTRAINT ck_taller_fecha_limite_inscripcion CHECK (fecha_limite_inscripcion <= fecha);
