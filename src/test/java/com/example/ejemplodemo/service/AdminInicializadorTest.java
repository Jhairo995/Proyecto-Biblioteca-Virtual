package com.example.ejemplodemo.service;

import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.Service.RolService;
import com.example.ejemplodemo.Service.UsuarioService;
import com.example.ejemplodemo.model.NivelCuenta;
import com.example.ejemplodemo.model.Rol;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import com.example.ejemplodemo.security.AdminInicializador;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminInicializadorTest {

    private static final String CORREO = "admin@codelibrary.com";

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private RolService rolService;

    // BCrypt real con costo mínimo: verifica que la contraseña guardada sea la esperada
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private Rol rolAdmin;

    @BeforeEach
    void preparar() {
        rolAdmin = rol(TipoAcceso.ADMINISTRADOR);
    }

    private AdminInicializador inicializador(String password, boolean restablecer) {
        return new AdminInicializador(usuarioRepository, passwordEncoder, rolService, CORREO, password, restablecer);
    }

    private static Rol rol(TipoAcceso acceso) {
        Rol rol = new Rol();
        rol.setNombre(acceso.getEtiqueta());
        rol.setAcceso(acceso);
        rol.setSistema(true);
        return rol;
    }

    private Usuario adminExistente(String contrasena) {
        Usuario admin = new Usuario();
        admin.setId(1L);
        admin.setNombre("Administrador");
        admin.setCorreo(CORREO);
        admin.setDni(UsuarioService.DNI_RESERVADO_ADMIN);
        admin.setRol(rolAdmin);
        admin.setActivo(true);
        admin.setContrasena(passwordEncoder.encode(contrasena));
        return admin;
    }

    private Usuario guardado() {
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("Sin ADMIN_PASSWORD crea el administrador con la contraseña admin123")
    void creaAdministradorConContrasenaPorDefecto() {
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.empty());
        when(rolService.rolBase(TipoAcceso.ADMINISTRADOR)).thenReturn(rolAdmin);

        inicializador("", true).run();

        Usuario admin = guardado();
        assertEquals(CORREO, admin.getCorreo());
        assertEquals(UsuarioService.DNI_RESERVADO_ADMIN, admin.getDni());
        assertEquals(TipoAcceso.ADMINISTRADOR, admin.getAcceso());
        assertEquals(NivelCuenta.PREMIUM, admin.getNivelCuenta());
        assertTrue(admin.isActivo());
        assertTrue(passwordEncoder.matches("admin123", admin.getContrasena()));
    }

    @Test
    @DisplayName("Usa la contraseña de ADMIN_PASSWORD cuando está definida")
    void creaAdministradorConContrasenaConfigurada() {
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.empty());
        when(rolService.rolBase(TipoAcceso.ADMINISTRADOR)).thenReturn(rolAdmin);

        inicializador("OtraClave99", true).run();

        assertTrue(passwordEncoder.matches("OtraClave99", guardado().getContrasena()));
    }

    @Test
    @DisplayName("No crea el administrador si otro usuario ocupa el DNI reservado")
    void noCreaSiElDniReservadoEstaOcupado() {
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.empty());
        when(usuarioRepository.existsByDni(UsuarioService.DNI_RESERVADO_ADMIN)).thenReturn(true);

        inicializador("admin123", true).run();

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Si el administrador ya está correcto no lo modifica")
    void noModificaAdministradorCorrecto() {
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(adminExistente("admin123")));

        inicializador("admin123", true).run();

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Restablece la contraseña, el rol y la cuenta activa de un administrador modificado")
    void reparaAdministradorModificado() {
        Usuario admin = adminExistente("clave-cambiada");
        admin.setRol(rol(TipoAcceso.LECTOR));
        admin.setActivo(false);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(admin));
        when(rolService.rolBase(TipoAcceso.ADMINISTRADOR)).thenReturn(rolAdmin);

        inicializador("admin123", true).run();

        Usuario reparado = guardado();
        assertEquals(TipoAcceso.ADMINISTRADOR, reparado.getAcceso());
        assertTrue(reparado.isActivo());
        assertTrue(passwordEncoder.matches("admin123", reparado.getContrasena()));
    }

    @Test
    @DisplayName("Con ADMIN_RESET_PASSWORD=false conserva la contraseña que ya tenía")
    void conservaContrasenaSiNoSeRestablece() {
        Usuario admin = adminExistente("clave-cambiada");
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(admin));

        inicializador("admin123", false).run();

        verify(usuarioRepository, never()).save(any());
        assertTrue(passwordEncoder.matches("clave-cambiada", admin.getContrasena()));
    }
}
