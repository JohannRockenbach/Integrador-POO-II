ALTER TABLE taller ADD COLUMN estado VARCHAR(20);

-- Los talleres que ya existen quedan abiertos.
UPDATE taller SET estado = 'ABIERTO';

ALTER TABLE taller ALTER COLUMN estado SET NOT NULL;

ALTER TABLE taller ADD CONSTRAINT ck_taller_estado CHECK (estado IN ('ABIERTO', 'CERRADO'));
