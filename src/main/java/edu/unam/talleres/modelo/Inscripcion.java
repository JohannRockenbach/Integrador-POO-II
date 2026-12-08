package edu.unam.talleres.modelo;

import java.text.Normalizer;
import java.util.regex.Pattern;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;

@Entity
public class Inscripcion {

    private static final Pattern CARACTERES_DEL_NOMBRE = Pattern.compile("[\\p{L} '\\u2019-]+");

    private static final Pattern FORMATO_DEL_DOCUMENTO = Pattern.compile("[0-9]{7,9}");

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "inscripcion_seq")
    @SequenceGenerator(name = "inscripcion_seq", sequenceName = "inscripcion_seq", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "taller_id", nullable = false)
    private Taller taller;

    @Column(length = 100, nullable = false)
    private String nombre;

    @Column(length = 9, nullable = false)
    private String documento;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private EstadoInscripcion estado;

    protected Inscripcion() {
    }

    public Inscripcion(Taller taller, String nombre, String documento) {
        // UC-002 BR-001: el taller, el nombre y el documento son obligatorios.
        if (taller == null) {
            throw new InscripcionException("El taller es obligatorio.");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new InscripcionException("El nombre es obligatorio.");
        }
        if (documento == null || documento.isBlank()) {
            throw new InscripcionException("El documento es obligatorio.");
        }
        // UC-002 BR-006: el nombre admite hasta 100 caracteres y el documento hasta 9,
        // sin contar los espacios de los extremos.
        if (nombre.strip().length() > 100) {
            throw new InscripcionException("El nombre admite hasta 100 caracteres.");
        }
        if (documento.strip().length() > 9) {
            throw new InscripcionException("El documento admite hasta 9 caracteres.");
        }
        this.taller = taller;
        this.nombre = nombreNormalizado(nombre);
        this.documento = documentoValido(documento);
        // UC-002 BR-004: la inscripción nace vigente.
        this.estado = EstadoInscripcion.VIGENTE;
    }

    // UC-002 BR-008: el nombre admite solo letras, espacios, apóstrofos (recto o tipográfico) y
    // guiones, con al menos una letra. Se guarda sin espacios en los extremos, con un solo espacio
    // entre palabras y con mayúscula inicial en cada palabra y después de cada guion o apóstrofo.
    private static String nombreNormalizado(String nombre) {
        // NFC: una letra acentuada puede llegar como letra más tilde combinable.
        String limpio = Normalizer.normalize(nombre.strip(), Normalizer.Form.NFC);
        if (!CARACTERES_DEL_NOMBRE.matcher(limpio).matches() || limpio.codePoints().noneMatch(Character::isLetter)) {
            throw new InscripcionException("El nombre admite solo letras, espacios, apóstrofos y guiones.");
        }
        StringBuilder resultado = new StringBuilder();
        boolean inicioDePalabra = true;
        for (int caracter : limpio.replaceAll(" +", " ").codePoints().toArray()) {
            resultado.appendCodePoint(
                    inicioDePalabra ? Character.toUpperCase(caracter) : Character.toLowerCase(caracter));
            // Lo que no es letra (espacio, apóstrofo o guion) separa palabras.
            inicioDePalabra = !Character.isLetter(caracter);
        }
        return resultado.toString();
    }

    // UC-002 BR-007: el documento admite solo dígitos, entre 7 y 9, sin contar los espacios de los extremos.
    private static String documentoValido(String documento) {
        String limpio = documento.strip();
        if (!FORMATO_DEL_DOCUMENTO.matcher(limpio).matches()) {
            throw new InscripcionException("El documento admite solo números, entre 7 y 9 dígitos.");
        }
        return limpio;
    }

    public Long getId() {
        return id;
    }

    public Taller getTaller() {
        return taller;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDocumento() {
        return documento;
    }

    public void cancelar() {
        // UC-003 BR-001: solo una inscripción en estado vigente puede pasar a cancelada.
        if (this.estado != EstadoInscripcion.VIGENTE) {
            throw new InscripcionException("La inscripción ya no está vigente.");
        }
        // UC-003 BR-002: la inscripción no se borra, se conserva como constancia sin vigencia.
        this.estado = EstadoInscripcion.CANCELADA;
    }
}
