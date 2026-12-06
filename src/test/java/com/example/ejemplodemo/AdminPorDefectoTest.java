package com.example.ejemplodemo;

import com.example.ejemplodemo.Repository.RolRepository;
import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import com.example.ejemplodemo.security.AdminInicializador;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

// Primer arranque: el administrador queda listo para entrar con admin@codelibrary.com / admin123
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:admin_por_defecto;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminPorDefectoTest {

    private static final String CORREO_ADMIN = "admin@codelibrary.com";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RolRepository rolRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private AdminInicializador adminInicializador;

    @Test
    @DisplayName("El administrador inicial entra con la contraseña admin123")
    void administradorEntraConContrasenaPorDefecto() throws Exception {
        mockMvc.perform(post("/login").param("correo", CORREO_ADMIN).param("contrasena", "admin123"))
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    @DisplayName("Al reiniciar se repara el administrador aunque lo hayan desactivado o cambiado su clave y rol")
    void reinicioReparaAdministrador() throws Exception {
        Usuario admin = usuarioRepository.findByCorreo(CORREO_ADMIN).orElseThrow();
        admin.setContrasena(passwordEncoder.encode("otra-clave"));
        admin.setActivo(false);
        admin.setRol(rolRepository.findFirstByAccesoAndSistemaTrue(TipoAcceso.LECTOR).orElseThrow());
        usuarioRepository.save(admin);

        adminInicializador.run();

        mockMvc.perform(post("/login").param("correo", CORREO_ADMIN).param("contrasena", "admin123"))
                .andExpect(redirectedUrl("/admin"));
    }
}
