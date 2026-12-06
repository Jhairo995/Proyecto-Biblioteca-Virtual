package com.example.ejemplodemo.security;

import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.Service.RolService;
import com.example.ejemplodemo.Service.UsuarioService;
import com.example.ejemplodemo.model.NivelCuenta;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Garantiza en cada arranque que exista el administrador inicial, ya que los administradores
 * no pueden registrarse públicamente. Se ejecuta después de DatosIniciales, que crea los roles del sistema.
 * <ul>
 *   <li>Si no existe, lo crea con la contraseña de ADMIN_PASSWORD ("admin123" si no se define).</li>
 *   <li>Si existe, lo repara: le devuelve el rol de administrador, lo reactiva y, mientras
 *       app.admin.restablecer-contrasena sea true, vuelve a poner la contraseña configurada.</li>
 * </ul>
 */
@Component
@Order(2)
public class AdminInicializador implements CommandLineRunner {

    // Contraseña del administrador cuando no se define la variable de entorno ADMIN_PASSWORD
    public static final String CONTRASENA_POR_DEFECTO = "admin123";

    private static final Logger log = LoggerFactory.getLogger(AdminInicializador.class);
    private static final String DNI_ADMIN = UsuarioService.DNI_RESERVADO_ADMIN;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final RolService rolService;
    private final String correo;
    private final String password;
    private final boolean restablecerContrasena;

    public AdminInicializador(UsuarioRepository usuarioRepository,
                              PasswordEncoder passwordEncoder,
                              RolService rolService,
                              @Value("${app.admin.correo}") String correo,
                              @Value("${app.admin.password:}") String password,
                              @Value("${app.admin.restablecer-contrasena:true}") boolean restablecerContrasena) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.rolService = rolService;
        this.correo = correo;
        // Una variable vacía (por ejemplo "ADMIN_PASSWORD=" en un .env) también usa la contraseña por defecto
        this.password = password == null || password.isBlank() ? CONTRASENA_POR_DEFECTO : password;
        this.restablecerContrasena = restablecerContrasena;
    }

    @Override
    public void run(String... args) {
        usuarioRepository.findByCorreo(correo).ifPresentOrElse(this::reparar, this::crear);
    }

    private void crear() {
        // Evita que la aplicación no arranque si otro usuario ya ocupa el DNI reservado
        if (usuarioRepository.existsByDni(DNI_ADMIN)) {
            log.error("No se creó el administrador: el DNI reservado {} ya pertenece a otro usuario.", DNI_ADMIN);
            return;
        }

        Usuario admin = new Usuario();
        admin.setNombre("Administrador");
        admin.setCorreo(correo);
        admin.setDni(DNI_ADMIN);
        admin.setRol(rolService.rolBase(TipoAcceso.ADMINISTRADOR));
        admin.setActivo(true);
        admin.setNivelCuenta(NivelCuenta.PREMIUM);
        admin.setContrasena(passwordEncoder.encode(password));
        usuarioRepository.save(admin);

        log.info("Administrador inicial creado: {}{}", correo, avisoContrasena());
    }

    // Deja la cuenta lista para iniciar sesión aunque se haya modificado desde el panel o en la base de datos
    private void reparar(Usuario admin) {
        List<String> cambios = new ArrayList<>();
        if (admin.getRol() == null || admin.getRol().getAcceso() != TipoAcceso.ADMINISTRADOR) {
            admin.setRol(rolService.rolBase(TipoAcceso.ADMINISTRADOR));
            cambios.add("rol de administrador");
        }
        if (!admin.isActivo()) {
            admin.setActivo(true);
            cambios.add("cuenta activa");
        }
        if (restablecerContrasena && !contrasenaVigente(admin)) {
            admin.setContrasena(passwordEncoder.encode(password));
            cambios.add("contraseña");
        }
        if (cambios.isEmpty()) {
            return;
        }
        usuarioRepository.save(admin);
        log.info("Administrador {} restablecido ({}){}", correo, String.join(", ", cambios), avisoContrasena());
    }

    private boolean contrasenaVigente(Usuario admin) {
        String guardada = admin.getContrasena();
        return guardada != null && !guardada.isBlank() && passwordEncoder.matches(password, guardada);
    }

    // Solo se muestra la contraseña cuando es la pública por defecto, nunca una definida en ADMIN_PASSWORD
    private String avisoContrasena() {
        return CONTRASENA_POR_DEFECTO.equals(password)
                ? " — contraseña por defecto \"" + CONTRASENA_POR_DEFECTO + "\" (defínela con ADMIN_PASSWORD)"
                : "";
    }
}
