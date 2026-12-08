# Use Case: Cerrar la inscripción de un taller

## Overview

**Use Case ID:** UC-005  
**Use Case Name:** Cerrar la inscripción de un taller  
**Primary Actor:** Bedel  
**Goal:** Cerrar la inscripción de un taller antes de su fecha límite para que no reciba más inscripciones  
**Trigger:** El bedel solicita cerrar la inscripción de un taller  
**Status:** Approved  

**Requirements:** [FR-005, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

- Existe al menos un taller con la inscripción abierta dado de alta por UC-001.

## Main Success Scenario

1. El bedel solicita cerrar la inscripción de un taller.
2. El sistema muestra solo los talleres con la inscripción abierta.
3. El bedel elige el taller.
4. El bedel confirma el cierre de la inscripción.
5. El sistema deja el taller cerrado y muestra la confirmación.

## Alternative Flows

### A1: No se eligió taller

**Trigger:** El bedel no eligió ningún taller (step 4)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que hay que elegir un taller.
2. Use case continues at step 3.

### A2: El taller ya no tiene la inscripción abierta

**Trigger:** Al confirmar, el taller ya no tiene la inscripción abierta, porque venció su fecha límite o ya estaba cerrado (step 4)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller ya no tiene la inscripción abierta.
2. Use case ends.

### A3: El taller cambió durante la confirmación

**Trigger:** El taller cambió entre la elección y la confirmación y el cierre no puede decidirse sobre datos actualizados (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller cambió y el cierre no quedó hecho.
2. Use case ends.

### A4: El bedel abandona el cierre

**Trigger:** El bedel decide no cerrar la inscripción (step 3)  
**Flow:**

1. El sistema descarta la elección.
2. Use case ends.

## Postconditions

### Success Postconditions

- El taller elegido queda cerrado y no recibe más inscripciones.
- Las inscripciones que el taller ya tenía siguen vigentes.

### Failure Postconditions

- Ningún taller queda cerrado.
- Las inscripciones existentes no se modifican.

## Business Rules

### BR-001: Un taller por vez

Se cierra la inscripción de un solo taller por vez.

### BR-002: Solo con la inscripción abierta

Solo se cierra la inscripción de un taller con la inscripción abierta: abierto y con la fecha actual menor o igual que su fecha límite de inscripción.

### BR-003: El cierre no afecta las inscripciones

El cierre de la inscripción no modifica las inscripciones que el taller ya tiene: las vigentes siguen vigentes y se pueden cancelar y consultar como siempre.

### BR-004: El taller cerrado no vuelve a abrirse

Un taller cerrado no vuelve a abrirse y no recibe inscripciones.
