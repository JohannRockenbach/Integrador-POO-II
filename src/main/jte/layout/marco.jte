@param gg.jte.Content contenido
@param String activo

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="utf-8"/>
    <meta name="viewport" content="width=device-width, initial-scale=1"/>
    <link rel="stylesheet" href="/webjars/bootstrap/5.3.3/css/bootstrap.min.css"/>
    <link rel="stylesheet" href="/webjars/bootstrap-icons/1.11.3/font/bootstrap-icons.min.css"/>
    <link rel="stylesheet" href="/estilo.css"/>
    <title>Talleres</title>
</head>
<body>
<header class="encabezado d-flex align-items-center gap-2 border-bottom px-3 py-2">
    <img src="/logo.svg" alt="Talleres" width="32" height="32"/>
    <div class="d-flex flex-column">
        <span class="encabezado-titulo">Talleres</span>
        <span class="encabezado-subtitulo">Integrador Programación Orientada a Objetos II</span>
    </div>
</header>
<div class="cuerpo d-flex">
    <nav class="menu d-flex flex-column p-3 border-end" style="min-width: 18rem;" aria-label="Menú principal">
        <p class="menu-titulo">Menú principal</p>
        @if(activo.equals("inicio"))
        <a class="btn btn-primary mb-2" href="/"><i class="bi bi-house me-2" aria-hidden="true"></i>Inicio</a>
        @else
        <a class="btn btn-outline-primary mb-2" href="/"><i class="bi bi-house me-2" aria-hidden="true"></i>Inicio</a>
        @endif
        @if(activo.equals("alta"))
        <a class="btn btn-primary mb-2" href="/talleres/nuevo"><i class="bi bi-plus-circle me-2" aria-hidden="true"></i>Dar de alta un taller</a>
        @else
        <a class="btn btn-outline-primary mb-2" href="/talleres/nuevo"><i class="bi bi-plus-circle me-2" aria-hidden="true"></i>Dar de alta un taller</a>
        @endif
        @if(activo.equals("edicion"))
        <a class="btn btn-primary mb-2" href="/talleres/edicion"><i class="bi bi-pencil-square me-2" aria-hidden="true"></i>Editar un taller</a>
        @else
        <a class="btn btn-outline-primary mb-2" href="/talleres/edicion"><i class="bi bi-pencil-square me-2" aria-hidden="true"></i>Editar un taller</a>
        @endif
        @if(activo.equals("inscribir"))
        <a class="btn btn-primary mb-2" href="/inscripciones/nueva"><i class="bi bi-person-plus me-2" aria-hidden="true"></i>Inscribir un participante</a>
        @else
        <a class="btn btn-outline-primary mb-2" href="/inscripciones/nueva"><i class="bi bi-person-plus me-2" aria-hidden="true"></i>Inscribir un participante</a>
        @endif
        @if(activo.equals("cancelar"))
        <a class="btn btn-primary mb-2" href="/inscripciones/cancelar"><i class="bi bi-x-circle me-2" aria-hidden="true"></i>Cancelar una inscripción</a>
        @else
        <a class="btn btn-outline-primary mb-2" href="/inscripciones/cancelar"><i class="bi bi-x-circle me-2" aria-hidden="true"></i>Cancelar una inscripción</a>
        @endif
        @if(activo.equals("cierre"))
        <a class="btn btn-primary mb-2" href="/talleres/cierre"><i class="bi bi-lock me-2" aria-hidden="true"></i>Cerrar la inscripción de un taller</a>
        @else
        <a class="btn btn-outline-primary mb-2" href="/talleres/cierre"><i class="bi bi-lock me-2" aria-hidden="true"></i>Cerrar la inscripción de un taller</a>
        @endif
        @if(activo.equals("consultar"))
        <a class="btn btn-primary mb-2" href="/talleres"><i class="bi bi-list-ul me-2" aria-hidden="true"></i>Consultar inscriptos</a>
        @else
        <a class="btn btn-outline-primary mb-2" href="/talleres"><i class="bi bi-list-ul me-2" aria-hidden="true"></i>Consultar inscriptos</a>
        @endif
    </nav>
    <main class="p-4 flex-grow-1">
        <div class="panel">
            ${contenido}
        </div>
    </main>
</div>
</body>
</html>
