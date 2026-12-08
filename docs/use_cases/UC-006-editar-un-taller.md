# Use Case: Editar un taller

## Overview

**Use Case ID:** UC-006  
**Use Case Name:** Editar un taller  
**Primary Actor:** Bedel  
**Goal:** Corregir el nombre, la fecha de inicio, la fecha límite de inscripción o el cupo de un taller cargado con error sin perder las inscripciones vigentes  
**Trigger:** El bedel detecta un dato incorrecto en un taller y decide corregirlo  
**Status:** Draft  

**Requirements:** [FR-006, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

- Existe al menos un taller dado de alta por UC-001.

## Main Success Scenario

1. El bedel solicita editar un taller.
2. El sistema muestra los talleres existentes.
3. El bedel elige el taller.
4. El sistema muestra el formulario de edición con el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo actuales del taller.
5. El bedel corrige el nombre, la fecha de inicio, la fecha límite de inscripción o el cupo del taller.
6. El bedel confirma la edición.
7. El sistema guarda el taller con los datos corregidos y muestra la confirmación.

## Alternative Flows

### A1: Datos faltantes o inválidos

**Trigger:** Faltan datos o algún dato es inválido (step 6)  
**Flow:**

1. El sistema muestra un mensaje en español que indica qué dato falta o es inválido, sin perder los datos ingresados.
2. Use case continues at step 5.

### A2: El cupo queda por debajo de las inscripciones vigentes

**Trigger:** El cupo ingresado es menor que la cantidad de inscripciones vigentes del taller (step 7)  
**Flow:**

1. El sistema no guarda la edición y muestra un mensaje en español que indica que el cupo no puede ser menor que la cantidad de inscripciones vigentes.
2. Use case continues at step 5.

### A3: El taller cambió durante la confirmación

**Trigger:** El taller cambió entre la elección y la confirmación y la edición no puede decidirse sobre datos actualizados (step 7)  
**Flow:**

1. El sistema no guarda la edición y muestra un mensaje en español que indica que el taller cambió y la edición no quedó hecha.
2. Use case ends.

### A4: El taller elegido no existe

**Trigger:** El taller elegido no existe al abrir el formulario de edición (step 4)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que no se encontró el taller.
2. Use case ends.

### A5: El bedel abandona la edición

**Trigger:** El bedel decide no guardar la edición (step 5)  
**Flow:**

1. El sistema no guarda ningún cambio.
2. Use case ends.

## Postconditions

### Success Postconditions

- El taller queda con el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo corregidos.
- Las inscripciones vigentes del taller se conservan y siguen vigentes.
- El taller conserva su fecha de alta y su estado.
- El taller cumple las reglas del alta: fecha de alta anterior a la fecha límite de inscripción y fecha límite de inscripción anterior o igual a la fecha de inicio.

### Failure Postconditions

- El taller conserva los datos que tenía antes de la edición.
- Las inscripciones vigentes del taller siguen vigentes.
- Ningún otro taller cambia.

## Business Rules

### BR-001: Datos editables

La edición corrige únicamente el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo del taller. La fecha de alta y el estado del taller no se editan.

### BR-002: Reglas del alta

Al guardar la edición se validan las reglas del alta (UC-001 BR-001 y UC-001 BR-002): el nombre es obligatorio y admite hasta 100 caracteres; la fecha de inicio y la fecha límite de inscripción son obligatorias y se cargan con formato dd/mm/aaaa; debe cumplirse fecha de alta < fecha límite de inscripción <= fecha de inicio; el cupo es un entero mayor que cero y menor o igual a cien. Si no se cumple, el flujo A1 indica qué dato es inválido.

### BR-003: El cupo respeta las inscripciones vigentes

El cupo no puede quedar por debajo de la cantidad de inscripciones vigentes del taller, porque el taller ya no tendría lugar para quienes están anotados. Las inscripciones canceladas no cuentan.

### BR-004: La edición conserva las inscripciones y el estado

La edición no cambia las inscripciones del taller: las vigentes siguen vigentes y las canceladas siguen canceladas. La edición no cambia el estado del taller ni reabre un taller cerrado.
