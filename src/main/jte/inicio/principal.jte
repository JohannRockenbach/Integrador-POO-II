@param edu.unam.talleres.dto.ResumenTalleres resumen

@template.layout.marco(
        contenido = @`
        <section class="portada-banner">
            <h1>Inscripción a talleres</h1>
            <p>Elegí una acción en la barra lateral.</p>
        </section>

        <section class="row g-3 mb-4" aria-label="Resumen de talleres">
            <div class="col-md-4">
                <article class="indicador">
                    <h2>Talleres abiertos</h2>
                    <i class="bi bi-calendar-check" aria-hidden="true"></i>
                    <p class="indicador-valor">${resumen.talleresAbiertos()}</p>
                    <p class="indicador-detalle">Con la inscripción abierta</p>
                </article>
            </div>
            <div class="col-md-4">
                <article class="indicador">
                    <h2>Inscriptos vigentes</h2>
                    <i class="bi bi-people" aria-hidden="true"></i>
                    <p class="indicador-valor">${resumen.inscriptosVigentes()}</p>
                    <p class="indicador-detalle">En todos los talleres</p>
                </article>
            </div>
            <div class="col-md-4">
                <article class="indicador">
                    <h2>Próximos cierres</h2>
                    <i class="bi bi-clock" aria-hidden="true"></i>
                    <p class="indicador-valor">${resumen.proximosCierres()}</p>
                    <p class="indicador-detalle">Cierran en 5 días o menos</p>
                </article>
            </div>
        </section>

        <section class="portada-tabla">
            <h2>Estado de los talleres</h2>
            @if(resumen.talleres().isEmpty())
            <p class="alert alert-info mb-0">Todavía no hay talleres cargados.</p>
            @else
            <div class="table-responsive">
                <table class="table">
                    <thead>
                        <tr>
                            <th>Taller</th>
                            <th>Fecha límite</th>
                            <th>Cupo</th>
                            <th>Estado</th>
                        </tr>
                    </thead>
                    <tbody>
                        @for(var taller : resumen.talleres())
                        <tr>
                            <td>${taller.nombre()}</td>
                            <td>${taller.fechaLimite()}</td>
                            <td>${taller.cupo()}</td>
                            <td><span class="estado ${taller.claseEstado()}">${taller.estado()}</span></td>
                        </tr>
                        @endfor
                    </tbody>
                </table>
            </div>
            @endif
        </section>
        `,
        activo = "inicio"
)
