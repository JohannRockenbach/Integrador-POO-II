# Diseño del sistema Talleres

Qué patrones, principios SOLID y principios GRASP usa el código, dónde y por qué. También se
anota dónde no se cumplen del todo. Las decisiones vigentes están en [`docs/adr/`](docs/adr/); este
documento las explica desde el diseño orientado a objetos y no las reemplaza.

## Diagramas de clases

Se separan en tres para que se puedan leer. Se omiten los getters, los constructores sin argumentos
que exige JPA y las clases de arranque.

### Dominio (`modelo`)

```mermaid
classDiagram
    direction LR

    class Taller {
        -Long id
        -String nombre
        -LocalDate fecha
        -LocalDate fechaAlta
        -LocalDate fechaLimiteInscripcion
        -int cupo
        -EstadoTaller estado
        -long version
        +Taller(nombre, fecha, fechaLimite, cupo, fechaDeAlta)
        +editar(nombre, fecha, fechaLimite, cupo)
        +inscripcionAbierta(fechaActual) boolean
        +controlarInscripcionAbierta(fechaActual)
        +cerrar(fechaActual)
        +inscribir(nombre, documento, vigentes, duplicado) Inscripcion
        +cierraPronto(fechaActual) boolean
        +situacion(fechaActual) SituacionTaller
    }

    class Inscripcion {
        -Long id
        -String nombre
        -String documento
        -EstadoInscripcion estado
        +Inscripcion(taller, nombre, documento)
        +cancelar()
    }

    class EstadoTaller {
        <<enumeration>>
        ABIERTO
        CERRADO
    }

    class EstadoInscripcion {
        <<enumeration>>
        VIGENTE
        CANCELADA
    }

    class SituacionTaller {
        <<enumeration>>
        ABIERTO
        CIERRA_PRONTO
        CERRADO
    }

    class RuntimeException
    class TallerException
    class InscripcionException
    class ConflictoConcurrenciaException

    Inscripcion "0..*" --> "1" Taller : pertenece a
    Taller ..> Inscripcion : crea
    Taller --> EstadoTaller
    Taller ..> SituacionTaller : calcula
    Inscripcion --> EstadoInscripcion

    RuntimeException <|-- TallerException
    RuntimeException <|-- InscripcionException
    InscripcionException <|-- ConflictoConcurrenciaException

    Taller ..> TallerException : lanza
    Taller ..> InscripcionException : lanza
    Inscripcion ..> InscripcionException : lanza
```

### Capas (`controlador`, `servicio`, `repositorio`)

```mermaid
classDiagram
    direction LR

    class TallerController {
        <<controlador>>
    }
    class InscripcionController {
        <<controlador>>
    }
    class CancelacionController {
        <<controlador>>
    }
    class ConsultaController {
        <<controlador>>
    }
    class CierreController {
        <<controlador>>
    }
    class EdicionController {
        <<controlador>>
    }
    class InicioController {
        <<controlador>>
    }

    class TallerService {
        <<servicio>>
        +darDeAlta()
    }
    class ResumenService {
        <<servicio>>
        +resumen()
    }
    class ConsultaService {
        <<servicio>>
        +talleres()
        +consulta(tallerId)
    }
    class InscripcionService {
        <<fachada>>
        +talleres()
        +inscribir()
    }
    class CancelacionService {
        <<fachada>>
        +vigentes()
        +cancelar()
    }
    class CierreService {
        <<fachada>>
        +talleres()
        +cerrar()
    }
    class EdicionService {
        <<fachada>>
        +talleres()
        +datos(tallerId)
        +editar()
    }

    class InscripcionTransaccional {
        <<transaccional>>
    }
    class CancelacionTransaccional {
        <<transaccional>>
    }
    class CierreTransaccional {
        <<transaccional>>
    }
    class EdicionTransaccional {
        <<transaccional>>
    }

    class TallerRepository {
        <<interface>>
        +findAllByOrderByIdAsc()
        +buscarParaInscribir(id)
    }
    class InscripcionRepository {
        <<interface>>
        +countByTallerAndEstado()
        +existsByTallerAndDocumentoAndEstado()
        +findByTallerAndEstadoOrderByIdAsc()
        +findByEstadoOrderByIdAsc()
    }
    class JpaRepository {
        <<interface>>
    }
    class Clock {
        <<java.time>>
    }

    InicioController --> ResumenService
    ResumenService --> TallerRepository
    ResumenService --> InscripcionRepository
    ResumenService --> Clock
    TallerController --> TallerService
    ConsultaController --> ConsultaService
    InscripcionController --> InscripcionService
    CancelacionController --> CancelacionService
    CierreController --> CierreService
    EdicionController --> EdicionService

    InscripcionService --> InscripcionTransaccional
    CancelacionService --> CancelacionTransaccional
    CierreService --> CierreTransaccional
    EdicionService --> EdicionTransaccional

    TallerService --> TallerRepository
    TallerService --> Clock
    ConsultaService --> TallerRepository
    ConsultaService --> InscripcionRepository
    InscripcionTransaccional --> TallerRepository
    InscripcionTransaccional --> InscripcionRepository
    InscripcionTransaccional --> Clock
    CancelacionTransaccional --> TallerRepository
    CancelacionTransaccional --> InscripcionRepository
    CierreTransaccional --> TallerRepository
    CierreTransaccional --> Clock
    EdicionTransaccional --> TallerRepository
    EdicionTransaccional --> InscripcionRepository

    JpaRepository <|-- TallerRepository
    JpaRepository <|-- InscripcionRepository
```

### Datos entre capas (`dto`)

```mermaid
classDiagram
    direction LR

    class FormularioAltaTaller {
        <<record>>
        +vacio() FormularioAltaTaller$
        +conError() FormularioAltaTaller$
    }
    class FormularioInscripcion {
        <<record>>
    }
    class FormularioCancelacion {
        <<record>>
    }
    class ConsultaFormulario {
        <<record>>
    }
    class FormularioCierre {
        <<record>>
    }
    class FormularioEdicion {
        <<record>>
        +seleccion() FormularioEdicion$
        +edicion() FormularioEdicion$
    }
    class DatosEdicionTaller {
        <<record>>
    }
    class ResumenTalleres {
        <<record>>
    }
    class TallerResumen {
        <<record>>
    }
    class TallerOpcion {
        <<record>>
    }
    class TallerEdicionOpcion {
        <<record>>
    }
    class InscripcionOpcion {
        <<record>>
    }
    class InscriptoOpcion {
        <<record>>
    }

    ResumenTalleres o-- TallerResumen
    FormularioInscripcion o-- TallerOpcion
    FormularioCierre o-- TallerOpcion
    ConsultaFormulario o-- TallerOpcion
    ConsultaFormulario o-- InscriptoOpcion
    FormularioCancelacion o-- InscripcionOpcion
    FormularioEdicion o-- TallerEdicionOpcion
```

## Patrones de diseño

### Arquitectura y persistencia

| Patrón | Dónde | Por qué |
|---|---|---|
| Arquitectura en capas | `controlador` → `servicio` → `repositorio` → `modelo` | La organización por caso de uso generaba un ciclo entre paquetes y código repetido (ADR-005). `ArquitecturaTest` verifica que no vuelva. |
| MVC | `@Controller`, plantillas JTE y records de `dto` | Separa recibir el pedido, decidir y dibujar la pantalla. |
| Modelo de dominio (rico) | `Taller`, `Inscripcion` | Las reglas viven junto a los datos que usan y se prueban sin base ni Spring (ADR-002). |
| Repository | `TallerRepository`, `InscripcionRepository` | Los servicios piden objetos del dominio sin escribir SQL. |
| DTO | records de `dto` | Las plantillas reciben datos ya cargados y nunca entidades con asociaciones perezosas (ADR-001). |
| Bloqueo optimista | `Taller.version` y `buscarParaInscribir` | Dos operaciones simultáneas no pueden superar el cupo, sin bloquear filas (ADR-003). En la edición, la versión viaja en el formulario para detectar cambios entre que se abre y se confirma. |
| Inyección de dependencias | constructores de controladores y servicios | Las pruebas reemplazan el `Clock` o un bean sin tocar el código (ADR-010). |

### Patrones GoF

El código **no implementa a mano ningún patrón del catálogo GoF**. Los que aparecen los aporta Spring:

- **Proxy:** `@Transactional` envuelve cada bean transaccional. El commit ocurre en el proxy, después
  de que termina el método, y por eso un `catch` escrito adentro no ve el conflicto de versión
  (ADR-009).
- **Singleton:** los beans, incluido el `Clock`, tienen una sola instancia que administra el
  contenedor. No hay constructores privados ni `getInstancia()`.

Dos casos que se parecen a un patrón y conviene nombrar con cuidado:

- **Las fachadas de `servicio`** (`InscripcionService` y las otras tres) llaman al bean transaccional y
  traducen `ObjectOptimisticLockingFailureException` a `ConflictoConcurrenciaException`. ADR-009 las
  llama «fachada», pero no son la Fachada de GoF, que simplifica un subsistema de varias clases: cada
  una envuelve una sola. Se parecen a un Decorator, sin la interfaz común que ese patrón exige.
- **Los métodos estáticos** `vacio()`, `conError()`, `seleccion()` y `edicion()` dan nombre a las
  formas de construir un formulario. Son métodos de fábrica estáticos, no el patrón Factory Method.

### Patrones que no se usaron

| Patrón | Por qué no |
|---|---|
| State | `EstadoTaller` y `EstadoInscripcion` tienen dos valores y una sola transición, sin retorno. Un enum alcanza (ADR-007, ADR-011). |
| Strategy | Ninguna regla tiene variantes intercambiables. |
| Observer | Ninguna operación tiene que avisar a otros módulos. |

## Principios SOLID

| Principio | Cómo se aplica | Límite actual |
|---|---|---|
| **S** — Responsabilidad única | El controlador convierte texto y elige la pantalla; el servicio orquesta; la entidad aplica reglas; el repositorio consulta. La fachada solo traduce el conflicto y el bean transaccional solo lleva el caso de uso. | `Taller` repite las validaciones en el constructor y en `editar`. `TallerController` y `EdicionController` repiten la conversión de fechas y cupo. `EdicionTransaccional` arma el texto «Abierto»/«Cerrado», que es de presentación. |
| **O** — Abierto/cerrado | UC-005 y UC-006 se agregaron con controladores, servicios y plantillas nuevas, sin reescribir los de inscribir, cancelar o consultar. | Es parcial: hubo que modificar `Taller` y `layout/marco.jte`, que repite un `if` por cada botón. |
| **L** — Sustitución de Liskov | La única herencia propia es la de las excepciones. `ConflictoConcurrenciaException` se puede usar donde se espera una `InscripcionException`, y los controladores de inscribir y cancelar la atrapan con el mismo `catch`. | La excepción también la usan el cierre y la edición, que son operaciones sobre el taller: heredar de `InscripcionException` ahí no tiene sentido de dominio. |
| **I** — Segregación de interfaces | Hay un repositorio por entidad y cada controlador depende de un servicio con solo las operaciones de su caso de uso. | `JpaRepository` expone muchos más métodos de los que se usan. |
| **D** — Inversión de dependencias | Los servicios dependen de las interfaces de repositorio y de `java.time.Clock`, no de implementaciones. `modelo` no depende de Spring. | Los controladores y las fachadas dependen de clases concretas. Con una sola implementación, agregar interfaces no aportaría nada hoy. |

## Principios GRASP

| Principio | Dónde y por qué |
|---|---|
| **Experto en información** | `Taller` sabe su estado y su fecha límite, así que responde `inscripcionAbierta` y decide `cerrar`. `Inscripcion` sabe si está vigente y decide `cancelar`. |
| **Creador** | `Taller.inscribir` crea la `Inscripcion`: la registra contra sí mismo y controla antes el cupo y los duplicados. |
| **Controlador** | Cada caso de uso tiene un `@Controller` que recibe el evento de la pantalla y delega en un servicio. No decide reglas de negocio. |
| **Bajo acoplamiento** | Las dependencias van en un solo sentido y las plantillas no conocen las entidades. |
| **Alta cohesión** | Cada controlador y cada servicio atiende un solo caso de uso. |
| **Polimorfismo** | Se usa poco: solo en la jerarquía de excepciones. No hay condicionales por tipo que justifiquen más. |
| **Fabricación pura** | Servicios, repositorios y `ConfiguracionReloj` no son conceptos del dominio; existen para no cargar las entidades con transacciones, consultas o la hora del sistema. |
| **Indirección** | La fachada se interpone entre el controlador y la transacción para recibir el fallo del commit. El repositorio se interpone entre el servicio y la base. |
| **Variaciones protegidas** | `Clock` aísla la fecha actual, `ConflictoConcurrenciaException` aísla la excepción de Spring y los records de `dto` aíslan las pantallas de las entidades. |

## Diferencias entre el diseño decidido y el código

- ADR-002 pide que el servicio obtenga el dato externo y que **decida la entidad**. Así lo hace
  `Taller.inscribir`, que recibe `vigentes` y `duplicado`. En la edición, en cambio,
  `EdicionTransaccional` compara el cupo con las inscripciones vigentes (UC-006 BR-003).
- `ConsultaResultado` es un record declarado dentro de `ConsultaService`. Según la convención de
  paquetes (ADR-005), los records que viajan entre capas van en `dto`.
- El constructor de `Inscripcion` es público, así que se puede crear una sin pasar por el control de
  cupo de `Taller.inscribir`.
