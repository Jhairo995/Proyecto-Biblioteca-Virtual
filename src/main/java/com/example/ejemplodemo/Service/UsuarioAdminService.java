package com.example.ejemplodemo.Service;

import com.example.ejemplodemo.Repository.EventoLibroRepository;
import com.example.ejemplodemo.Repository.LecturaRepository;
import com.example.ejemplodemo.Repository.LibroRepository;
import com.example.ejemplodemo.Repository.MetaEscritorRepository;
import com.example.ejemplodemo.Repository.SuscripcionRepository;
import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.dto.UsuarioForm;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.NivelCuenta;
import com.example.ejemplodemo.model.Rol;
import com.example.ejemplodemo.model.Suscripcion;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import com.example.ejemplodemo.security.SesionesUsuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

// Gestión de usuarios desde el panel de administración
@Service
public class UsuarioAdminService {

    private final UsuarioRepository usuarioRepository;
    private final LibroRepository libroRepository;
    private final LecturaRepository lecturaRepository;
    private final RolService rolService;
    private final PasswordEncoder passwordEncoder;
    private final SesionesUsuario sesionesUsuario;
    private final EventoLibroRepository eventoRepository;
    private final MetaEscritorRepository metaRepository;
    private final SuscripcionService suscripcionService;
    private final SuscripcionRepository suscripcionRepository;

    public UsuarioAdminService(UsuarioRepository usuarioRepository,
                               LibroRepository libroRepository,
                               LecturaRepository lecturaRepository,
                               RolService rolService,
                               PasswordEncoder passwordEncoder,
                               SesionesUsuario sesionesUsuario,
                               EventoLibroRepository eventoRepository,
                               MetaEscritorRepository metaRepository,
                               SuscripcionService suscripcionService,
                               SuscripcionRepository suscripcionRepository) {
        this.usuarioRepository = usuarioRepository;
        this.libroRepository = libroRepository;
        this.lecturaRepository = lecturaRepository;
        this.rolService = rolService;
        this.passwordEncoder = passwordEncoder;
        this.sesionesUsuario = sesionesUsuario;
        this.eventoRepository = eventoRepository;
        this.metaRepository = metaRepository;
        this.suscripcionService = suscripcionService;
        this.suscripcionRepository = suscripcionRepository;
    }

    // plan: PREMIUM, GRATUITO o null (todos)
    public Page<Usuario> buscar(String texto, Long rolId, Boolean activo, NivelCuenta plan, Pageable pageable) {
        return usuarioRepository.buscar(Textos.patronBusqueda(texto), rolId, activo,
                plan == null ? null : plan.name(), TipoAcceso.ADMINISTRADOR, LocalDateTime.now(), pageable);
    }

    public Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado."));
    }

    public long contarTodos() {
        return usuarioRepository.count();
    }

    public long contarActivos() {
        return usuarioRepository.countByActivoTrue();
    }

    public List<Libro> librosDe(Usuario usuario) {
        return libroRepository.findByEscritorOrderByFechaRegistroDesc(usuario);
    }

    public long lecturasDe(Usuario usuario) {
        return lecturaRepository.countByLector(usuario);
    }

    public List<Suscripcion> suscripcionesDe(Usuario usuario) {
        return suscripcionService.historial(usuario);
    }

    // actor: administrador que crea la cuenta (queda como quien regaló el Premium, si hay meses de regalo)
    @Transactional
    public Usuario crear(UsuarioForm form, Usuario actor) {
        Datos datos = normalizar(form);
        if (form.getContrasena() == null || form.getContrasena().isEmpty()) {
            throw new ReglaNegocioException("contrasena", "La contraseña es obligatoria.");
        }
        validarContrasena(form);
        validarCorreo(datos.correo(), null);
        Rol rol = rolService.paraAsignar(form.getRolId());
        validarRegalo(form, rol);

        Usuario usuario = new Usuario();
        aplicar(usuario, datos, rol, form);
        usuario.setContrasena(passwordEncoder.encode(form.getContrasena()));
        Usuario creado = usuarioRepository.save(usuario);
        if (form.mesesARegalar() > 0) {
            suscripcionService.regalar(creado, form.mesesARegalar(), actor);
        }
        return creado;
    }

    @Transactional
    public Usuario actualizar(Long id, UsuarioForm form, Usuario actor) {
        Usuario usuario = buscar(id);
        Datos datos = normalizar(form);
        validarContrasena(form);
        validarCorreo(datos.correo(), usuario.getId());
        // La sesión se identifica por el correo: cambiar el propio correo cerraría la sesión actual
        if (esMismo(usuario, actor) && !usuario.getCorreo().equalsIgnoreCase(datos.correo())) {
            throw new ReglaNegocioException("correo", "No puedes cambiar tu propio correo mientras tienes la sesión iniciada.");
        }
        Rol rol = rolService.paraAsignar(form.getRolId());
        protegerAdministradores(usuario, rol.getAcceso(), form.isActivo(), actor);
        validarRegalo(form, rol);
        if (form.isCancelarPremium() && form.mesesARegalar() > 0) {
            throw new ReglaNegocioException("mesesRegalo", "No puedes cancelar el Premium y regalar meses a la vez.");
        }

        // Datos con los que el usuario inició sesión: si cambian, sus sesiones abiertas dejan de ser válidas
        String correoAnterior = usuario.getCorreo();
        boolean cambiaAcceso = usuario.getAcceso() != rol.getAcceso();
        boolean seDesactiva = usuario.isActivo() && !form.isActivo();
        boolean cambiaContrasena = form.getContrasena() != null && !form.getContrasena().isEmpty();

        aplicar(usuario, datos, rol, form);
        if (cambiaContrasena) {
            usuario.setContrasena(passwordEncoder.encode(form.getContrasena()));
        }
        boolean cambiaCorreo = !correoAnterior.equalsIgnoreCase(usuario.getCorreo());
        if (!esMismo(usuario, actor) && (cambiaAcceso || seDesactiva || cambiaContrasena || cambiaCorreo)) {
            sesionesUsuario.cerrar(correoAnterior);
        }
        if (form.isCancelarPremium()) {
            suscripcionService.cancelar(usuario);
        } else if (form.mesesARegalar() > 0) {
            suscripcionService.regalar(usuario, form.mesesARegalar(), actor);
        }
        return usuario;
    }

    @Transactional
    public Usuario cambiarEstado(Long id, Usuario actor) {
        Usuario usuario = buscar(id);
        boolean nuevoEstado = !usuario.isActivo();
        protegerAdministradores(usuario, usuario.getAcceso(), nuevoEstado, actor);
        usuario.setActivo(nuevoEstado);
        if (!nuevoEstado) {
            sesionesUsuario.cerrar(usuario.getCorreo());
        }
        return usuario;
    }

    @Transactional
    public Usuario eliminar(Long id, Usuario actor) {
        Usuario usuario = buscar(id);
        if (esMismo(usuario, actor)) {
            throw new ReglaNegocioException("No puedes eliminar tu propia cuenta.");
        }
        if (esAdministradorActivo(usuario) && sinOtrosAdministradores(usuario)) {
            throw new ReglaNegocioException("Debe quedar al menos un administrador activo en la plataforma.");
        }
        long libros = libroRepository.countByEscritor(usuario);
        if (libros > 0) {
            throw new ReglaNegocioException("No se puede eliminar a «" + usuario.getNombre() + "»: es autor de " + libros
                    + " libro(s). Reasigna sus libros o desactiva la cuenta.");
        }
        lecturaRepository.deleteByLector(usuario);
        // Sus visitas y descargas se conservan como anónimas para no alterar las métricas de los libros
        eventoRepository.desvincularUsuario(usuario);
        metaRepository.eliminarDeEscritor(usuario);
        // Igual sus suscripciones (y los regalos que otorgó, si era administrador): las estadísticas de ingresos no cambian
        suscripcionRepository.desvincularUsuario(usuario);
        suscripcionRepository.desvincularOtorgante(usuario);
        usuarioRepository.delete(usuario);
        sesionesUsuario.cerrar(usuario.getCorreo());
        return usuario;
    }

    // Impide que el administrador se bloquee a sí mismo o deje la plataforma sin administradores activos
    private void protegerAdministradores(Usuario usuario, TipoAcceso nuevoAcceso, boolean nuevoActivo, Usuario actor) {
        if (esMismo(usuario, actor) && nuevoAcceso != TipoAcceso.ADMINISTRADOR) {
            throw new ReglaNegocioException("rolId", "No puedes quitarte el acceso de administrador a ti mismo.");
        }
        if (esMismo(usuario, actor) && !nuevoActivo) {
            throw new ReglaNegocioException("activo", "No puedes desactivar tu propia cuenta.");
        }
        boolean pierdeAdministracion = esAdministradorActivo(usuario)
                && (nuevoAcceso != TipoAcceso.ADMINISTRADOR || !nuevoActivo);
        if (pierdeAdministracion && sinOtrosAdministradores(usuario)) {
            throw new ReglaNegocioException("rolId", "Debe quedar al menos un administrador activo en la plataforma.");
        }
    }

    private static boolean esAdministradorActivo(Usuario usuario) {
        return usuario.isActivo() && usuario.getAcceso() == TipoAcceso.ADMINISTRADOR;
    }

    private boolean sinOtrosAdministradores(Usuario usuario) {
        return usuarioRepository.contarActivosPorAccesoExcepto(TipoAcceso.ADMINISTRADOR, usuario.getId()) == 0;
    }

    private static boolean esMismo(Usuario usuario, Usuario actor) {
        return actor != null && Objects.equals(usuario.getId(), actor.getId());
    }

    // La contraseña es opcional al editar; si se escribe, debe ser válida y coincidir con la confirmación
    private static void validarContrasena(UsuarioForm form) {
        String contrasena = form.getContrasena();
        if (contrasena == null || contrasena.isEmpty()) {
            return;
        }
        if (!UsuarioService.longitudContrasenaValida(contrasena)) {
            throw new ReglaNegocioException("contrasena", "La contraseña debe tener entre "
                    + UsuarioForm.CONTRASENA_MIN + " y " + UsuarioForm.CONTRASENA_MAX + " caracteres.");
        }
        if (!contrasena.equals(form.getConfirmacion())) {
            throw new ReglaNegocioException("confirmacion", "Las contraseñas no coinciden.");
        }
    }

    // Los administradores no tienen plan: no se les puede regalar Premium
    private static void validarRegalo(UsuarioForm form, Rol rol) {
        if (form.mesesARegalar() > 0 && rol.getAcceso() == TipoAcceso.ADMINISTRADOR) {
            throw new ReglaNegocioException("mesesRegalo",
                    "Las cuentas de administrador no tienen plan: ya acceden a todo el catálogo.");
        }
    }

    private void validarCorreo(String correo, Long id) {
        if (correo.length() > UsuarioService.CORREO_MAX || !UsuarioService.PATRON_CORREO.matcher(correo).matches()) {
            throw new ReglaNegocioException("correo", "Ingresa un correo electrónico válido.");
        }
        boolean ocupado = id == null
                ? usuarioRepository.existsByCorreoIgnoreCase(correo)
                : usuarioRepository.existsByCorreoIgnoreCaseAndIdNot(correo, id);
        if (ocupado) {
            throw new ReglaNegocioException("correo", "El correo ya está registrado por otro usuario.");
        }
    }

    private record Datos(String nombre, String correo) {
    }

    private static Datos normalizar(UsuarioForm form) {
        String nombre = Textos.obligatorio(form.getNombre(), "nombre", "El nombre es obligatorio.");
        if (!UsuarioService.nombreValido(nombre)) {
            throw new ReglaNegocioException("nombre", UsuarioService.MENSAJE_NOMBRE);
        }
        return new Datos(nombre, Textos.obligatorio(form.getCorreo(), "correo", "El correo es obligatorio."));
    }

    // El plan no se edita aquí: Premium solo se obtiene con una suscripción (compra o regalo)
    private static void aplicar(Usuario usuario, Datos datos, Rol rol, UsuarioForm form) {
        usuario.setNombre(datos.nombre());
        usuario.setCorreo(datos.correo());
        usuario.setRol(rol);
        usuario.setActivo(form.isActivo());
    }
}
