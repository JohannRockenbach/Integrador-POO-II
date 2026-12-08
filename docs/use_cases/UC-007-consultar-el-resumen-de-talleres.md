# Use Case: Consultar el resumen de talleres

## Overview

**Use Case ID:** UC-007  
**Use Case Name:** Consultar el resumen de talleres  
**Primary Actor:** Bedel  
**Goal:** Conocer la situación de los talleres desde la pantalla de inicio  
**Trigger:** El bedel quiere saber en qué situación están los talleres  
**Status:** Approved  

**Requirements:** [FR-007, NFR-001, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

- La aplicación está disponible en la máquina de bedelía.

## Main Success Scenario

1. El bedel abre la pantalla de inicio (`/`).
2. El sistema muestra los indicadores Talleres abiertos, Inscriptos vigentes y Próximos cierres.
3. El sistema muestra la tabla Estado de los talleres con las columnas Taller, Fecha límite, Cupo y Estado.

## Alternative Flows

### A1: No hay talleres cargados

**Trigger:** No hay ningún taller cargado (step 2)  
**Flow:**

1. El sistema muestra los indicadores Talleres abiertos, Inscriptos vigentes y Próximos cierres en cero.
2. El sistema muestra el mensaje "Todavía no hay talleres cargados.".
3. Use case ends.

## Postconditions

### Success Postconditions

- El bedel ve los indicadores y el estado de los talleres según los datos y la fecha actual al momento de la consulta.
- Los talleres y las inscripciones no se modifican.

### Failure Postconditions

- Los talleres y las inscripciones no se modifican.

## Business Rules

### BR-001: Inscripción abierta

Un taller tiene la inscripción abierta según UC-002 BR-005: está abierto y la fecha actual es menor o igual que su fecha límite de inscripción.

### BR-002: Cierra pronto

Un taller cierra pronto si tiene la inscripción abierta y faltan 5 días o menos para su fecha límite de inscripción. El día de la fecha límite también cuenta: el taller cierra pronto cuando de la fecha actual a la fecha límite hay entre 0 y 5 días.

### BR-003: Estado mostrado

La columna Estado muestra un único valor por taller:

- Cierra pronto: el taller cumple BR-002.
- Abierto: el taller tiene la inscripción abierta y no cumple BR-002.
- Cerrado: el taller no tiene la inscripción abierta, porque el bedel la cerró o porque venció su fecha límite de inscripción.

### BR-004: Indicadores

- Talleres abiertos cuenta todos los talleres con la inscripción abierta, incluidos los que cierran pronto.
- Inscriptos vigentes cuenta las inscripciones vigentes de todos los talleres, cualquiera sea su estado. Las inscripciones canceladas no cuentan.
- Próximos cierres cuenta los talleres que cierran pronto.

### BR-005: Contenido y orden de la tabla

La tabla muestra todos los talleres. Primero van los que tienen la inscripción abierta y después los de estado Cerrado. Cada grupo se ordena por fecha límite de inscripción ascendente. Dentro de un grupo, los talleres con la misma fecha límite van en el orden en que se dieron de alta.

### BR-006: Formato de las columnas

- Fecha límite muestra la fecha límite de inscripción con el formato dd/mm/aaaa.
- Cupo muestra la cantidad de inscripciones vigentes del taller y su cupo como "vigentes / cupo".

### BR-007: Solo consulta

La consulta no modifica talleres ni inscripciones. Un taller con la fecha límite vencida se muestra como Cerrado sin que cambien sus datos.
