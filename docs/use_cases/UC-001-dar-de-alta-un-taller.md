# Use Case: Dar de alta un taller

## Overview

**Use Case ID:** UC-001  
**Use Case Name:** Dar de alta un taller  
**Primary Actor:** Bedel  
**Goal:** Dar de alta un taller abierto para que pueda recibir inscripciones  
**Trigger:** El bedel decide ofrecer un nuevo taller de extensión  
**Status:** Approved  

**Requirements:** [FR-001, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

_Ninguna — el bedel puede dar de alta un taller en cualquier momento._

## Main Success Scenario

1. El bedel solicita dar de alta un taller.
2. El sistema muestra el formulario de alta con nombre, fecha de inicio, fecha límite de inscripción y cupo.
3. El bedel ingresa el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo del taller.
4. El bedel confirma el alta.
5. El sistema da de alta el taller en estado abierto y muestra la confirmación.

## Alternative Flows

### A1: Datos faltantes o inválidos

**Trigger:** Faltan datos o algún dato es inválido (step 3)  
**Flow:**

1. El sistema muestra un mensaje en español que indica qué dato falta o es inválido, sin perder los datos ingresados.
2. Use case continues at step 3.

### A2: El bedel abandona el alta

**Trigger:** El bedel decide no dar de alta el taller (step 3)  
**Flow:**

1. El sistema descarta los datos ingresados.
2. Use case ends.

## Postconditions

### Success Postconditions

- El taller queda dado de alta en estado abierto con su nombre, fecha de inicio, fecha límite de inscripción y cupo.
- El taller registra como fecha de alta la fecha actual del sistema.
- El taller puede recibir inscripciones.

### Failure Postconditions

- No se crea ningún taller.
- Los talleres ya existentes no se modifican.

## Business Rules

### BR-001: Datos obligatorios

El nombre, la fecha de inicio, la fecha límite de inscripción y el cupo son obligatorios para dar de alta un taller. Las fechas se cargan con formato dd/mm/aaaa. La fecha de alta es la fecha actual del sistema y no se ingresa. Debe cumplirse fecha de alta < fecha límite de inscripción <= fecha de inicio; si no se cumple, el mensaje del flujo A1 indica qué fecha es inválida. El cupo debe ser un número entero mayor que cero y menor o igual a cien.

### BR-002: Cupo mayor que cero

El cupo es un entero mayor que cero y menor o igual a cien.

### BR-003: El taller nace abierto

Todo taller dado de alta nace con el estado abierto y puede recibir inscripciones. La inscripción puede cerrarse después, según UC-005.

### BR-004: Largo del nombre

El nombre del taller admite hasta 100 caracteres, sin contar los espacios de los extremos. Un nombre que supera el máximo es inválido y se aplica el flujo alternativo A1, con el mensaje "El nombre admite hasta 100 caracteres." sin perder los datos ingresados.
