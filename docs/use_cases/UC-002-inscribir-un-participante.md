# Use Case: Inscribir un participante

## Overview

**Use Case ID:** UC-002  
**Use Case Name:** Inscribir un participante  
**Primary Actor:** Bedel  
**Goal:** Inscribir a un participante en un taller para que quede como inscripto vigente  
**Trigger:** Un participante pide inscribirse en un taller de extensión  
**Status:** Approved  

**Requirements:** [FR-002, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

- Existe al menos un taller con la inscripción abierta dado de alta por UC-001.

## Main Success Scenario

1. El bedel solicita inscribir un participante.
2. El sistema muestra solo los talleres con la inscripción abierta.
3. El bedel elige el taller e ingresa el nombre y el documento del participante.
4. El bedel confirma la inscripción.
5. El sistema deja la inscripción en estado vigente y muestra la confirmación.

## Alternative Flows

### A1: Datos faltantes o inválidos

**Trigger:** Faltan datos o algún dato es inválido (step 3)  
**Flow:**

1. El sistema muestra un mensaje en español que indica qué dato falta o es inválido, sin perder los datos ingresados.
2. Use case continues at step 3.

### A2: Cupo completo

**Trigger:** Las inscripciones vigentes ya cubren el cupo del taller (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller ya no tiene lugar.
2. Use case ends.

### A3: Documento ya inscripto

**Trigger:** El documento ya tiene una inscripción vigente en el taller (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que la persona ya está inscripta en el taller.
2. Use case ends.

### A4: El taller cambió durante la confirmación

**Trigger:** El taller cambió entre la elección y la confirmación y la inscripción no puede decidirse sobre datos actualizados (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller cambió y la inscripción no quedó hecha.
2. Use case ends.

### A5: El bedel abandona la inscripción

**Trigger:** El bedel decide no inscribir al participante (step 3)  
**Flow:**

1. El sistema descarta los datos ingresados.
2. Use case ends.

### A6: La inscripción al taller ya cerró

**Trigger:** Al confirmar, el taller ya no tiene la inscripción abierta porque venció la fecha límite o porque el bedel la cerró (UC-005) (step 4)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que la inscripción al taller ya cerró.
2. Use case ends.

## Postconditions

### Success Postconditions

- El participante queda como inscripto vigente en el taller elegido.
- El taller tiene un lugar disponible menos.

### Failure Postconditions

- No se crea ninguna inscripción.
- Las inscripciones vigentes existentes no se modifican.

## Business Rules

### BR-001: Datos obligatorios

El taller, el nombre y el documento son obligatorios para inscribir un participante.

### BR-002: Cupo

No se inscribe si las inscripciones vigentes ya cubren el cupo del taller.

### BR-003: Sin duplicados

La misma persona no queda dos veces vigente en el mismo taller. La persona se reconoce por el documento.

### BR-004: La inscripción nace vigente

Toda inscripción creada queda en estado vigente.

### BR-005: Inscripción hasta la fecha límite

Se inscribe hasta la fecha límite de inscripción del taller, inclusive. Solo se ofrecen y aceptan talleres con la inscripción abierta: abiertos y con la fecha actual menor o igual que la fecha límite de inscripción. Si al confirmar el taller ya no tiene la inscripción abierta, porque venció la fecha límite o porque el bedel la cerró (UC-005), no se inscribe y se informa con el mismo mensaje.

### BR-006: Largo de los datos

El nombre del participante admite hasta 100 caracteres y el documento hasta 9, sin contar los espacios de los extremos. Un dato que supera su máximo es inválido y se aplica A1: el mensaje en español indica cuál es el dato inválido y los datos ingresados no se pierden.

### BR-007: Formato del documento

El documento admite solo dígitos, entre 7 y 9, sin contar los espacios de los extremos. El largo máximo de BR-006 se controla primero. Un documento que no cumple el formato es inválido y se aplica A1 con el mensaje "El documento admite solo números, entre 7 y 9 dígitos.".

### BR-008: Nombre del participante

El nombre del participante admite solo letras (incluidas las acentuadas y la ñ), espacios, apóstrofos y guiones, con al menos una letra. El apóstrofo puede ser el recto (') o el tipográfico (’). Un nombre que no cumple es inválido y se aplica A1 con el mensaje "El nombre admite solo letras, espacios, apóstrofos y guiones.". El nombre se guarda sin espacios en los extremos, con un solo espacio entre palabras, y con la primera letra en mayúscula y el resto en minúscula en cada palabra y después de cada guion o apóstrofo.
