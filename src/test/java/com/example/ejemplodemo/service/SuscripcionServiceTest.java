package com.example.ejemplodemo.service;

import com.example.ejemplodemo.Repository.SuscripcionRepository;
import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.Service.PasarelaPagoSimulada;
import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.Service.SuscripcionService;
import com.example.ejemplodemo.dto.suscripcion.DatosTarjeta;
import com.example.ejemplodemo.dto.suscripcion.OpcionPlan;
import com.example.ejemplodemo.model.OrigenSuscripcion;
import com.example.ejemplodemo.model.Rol;
import com.example.ejemplodemo.model.Suscripcion;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SuscripcionServiceTest {

    private static final DatosTarjeta TARJETA = new DatosTarjeta("Ana Torres", "4242 4242 4242 4242", "12/40", "123");

    @Mock
    private SuscripcionRepository suscripcionRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasarelaPagoSimulada pasarela;
    @InjectMocks
    private SuscripcionService suscripcionService;

    private Usuario lector;

    @BeforeEach
    void preparar() {
        lector = usuario(5L, TipoAcceso.LECTOR);
    }

    private static Usuario usuario(Long id, TipoAcceso acceso) {
        Rol rol = new Rol();
        rol.setAcceso(acceso);
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNombre("Usuario " + id);
        usuario.setRol(rol);
        return usuario;
    }

    private void permitirGuardado(Usuario usuario) {
        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(suscripcionRepository.save(any(Suscripcion.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Descuentos por duración: 3 meses −5%, 6 meses −10%, 12 meses −20%")
    void descuentosPorDuracion() {
        assertEquals(0, SuscripcionService.descuentoPara(1));
        assertEquals(0, SuscripcionService.descuentoPara(2));
        assertEquals(5, SuscripcionService.descuentoPara(3));
        assertEquals(10, SuscripcionService.descuentoPara(6));
        assertEquals(10, SuscripcionService.descuentoPara(11));
        assertEquals(20, SuscripcionService.descuentoPara(12));
    }

    @Test
    @DisplayName("Precio mensual y total con redondeo a céntimos")
    void preciosRedondeados() {
        assertEquals(new BigDecimal("34.90"), SuscripcionService.precioMensualPara(1));
        assertEquals(new BigDecimal("33.16"), SuscripcionService.precioMensualPara(3));
        assertEquals(new BigDecimal("27.92"), SuscripcionService.precioMensualPara(12));

        LocalDateTime inicio = LocalDateTime.of(2026, 12, 6, 10, 0);
        OpcionPlan tresMeses = suscripcionService.opcion(3, inicio);
        assertEquals(new BigDecimal("99.48"), tresMeses.total());
        assertEquals(inicio.plusMonths(3), tresMeses.fin());
    }

    @Test
    @DisplayName("Pagar activa Premium por los meses elegidos y guarda solo marca y últimos 4 dígitos")
    void pagarActivaPremium() {
        permitirGuardado(lector);
        when(pasarela.cobrar(TARJETA, new BigDecimal("99.48"))).thenReturn(new PasarelaPagoSimulada.Cargo("Visa", "4242"));

        Suscripcion suscripcion = suscripcionService.pagar(lector, 3, TARJETA);

        assertEquals(OrigenSuscripcion.PAGO, suscripcion.getOrigen());
        assertEquals(new BigDecimal("99.48"), suscripcion.getMontoTotal());
        assertEquals(5, suscripcion.getDescuento());
        assertEquals("4242", suscripcion.getUltimosDigitos());
        assertTrue(suscripcion.getCodigoOperacion().startsWith("CL-"));
        assertTrue(lector.isPremium());
        assertEquals(suscripcion.getFechaFin(), lector.getPremiumHasta());
        verify(usuarioRepository).save(lector);
    }

    @Test
    @DisplayName("Si ya es Premium, los meses nuevos empiezan cuando termina el plan actual")
    void extensionSeAcumula() {
        LocalDateTime finActual = LocalDateTime.now().plusDays(10);
        lector.setPremiumHasta(finActual);
        permitirGuardado(lector);
        when(pasarela.cobrar(any(), any())).thenReturn(new PasarelaPagoSimulada.Cargo("Visa", "4242"));

        Suscripcion suscripcion = suscripcionService.pagar(lector, 1, TARJETA);

        assertEquals(finActual, suscripcion.getFechaInicio());
        assertEquals(finActual.plusMonths(1), lector.getPremiumHasta());
    }

    @Test
    @DisplayName("Si la pasarela rechaza la tarjeta no se guarda nada ni cambia el plan")
    void pagoRechazadoNoActiva() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(lector));
        when(pasarela.cobrar(any(), any())).thenThrow(new ReglaNegocioException("numeroTarjeta", "Tu banco rechazó el pago."));

        assertThrows(ReglaNegocioException.class, () -> suscripcionService.pagar(lector, 1, TARJETA));

        assertFalse(lector.isPremium());
        verify(suscripcionRepository, never()).save(any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un administrador no puede comprar Premium: no tiene plan")
    void administradorNoPaga() {
        Usuario admin = usuario(1L, TipoAcceso.ADMINISTRADOR);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThrows(ReglaNegocioException.class, () -> suscripcionService.pagar(admin, 1, TARJETA));

        verifyNoInteractions(pasarela);
        verify(suscripcionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Solo se compran entre 1 y 12 meses")
    void mesesFueraDeRango() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(lector));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () -> suscripcionService.pagar(lector, 13, TARJETA));

        assertEquals("meses", ex.getCampo());
        verifyNoInteractions(pasarela);
    }

    @Test
    @DisplayName("Un regalo del administrador no cuesta nada y queda registrado con quién lo otorgó")
    void regaloSinCosto() {
        Usuario admin = usuario(1L, TipoAcceso.ADMINISTRADOR);
        permitirGuardado(lector);

        Suscripcion regalo = suscripcionService.regalar(lector, 6, admin);

        assertEquals(OrigenSuscripcion.REGALO, regalo.getOrigen());
        assertEquals(0, regalo.getMontoTotal().signum());
        assertEquals(100, regalo.getDescuento());
        assertSame(admin, regalo.getOtorgadaPor());
        assertTrue(lector.isPremium());
        verifyNoInteractions(pasarela);
    }

    @Test
    @DisplayName("Un escritor también puede recibir Premium")
    void escritorRecibeRegalo() {
        Usuario escritor = usuario(7L, TipoAcceso.ESCRITOR);
        permitirGuardado(escritor);

        suscripcionService.regalar(escritor, 1, usuario(1L, TipoAcceso.ADMINISTRADOR));

        assertTrue(escritor.isPremium());
    }

    @Test
    @DisplayName("No se acumulan más de 36 meses de Premium por adelantado")
    void topeDeMesesAcumulados() {
        lector.setPremiumHasta(LocalDateTime.now().plusMonths(30));
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(lector));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> suscripcionService.regalar(lector, 12, usuario(1L, TipoAcceso.ADMINISTRADOR)));

        assertEquals("mesesRegalo", ex.getCampo());
        verify(suscripcionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cancelar termina el Premium hoy y marca como canceladas las suscripciones vigentes")
    void cancelarTerminaPremium() {
        lector.setPremiumHasta(LocalDateTime.now().plusMonths(2));
        Suscripcion vigente = new Suscripcion();
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(lector));
        when(suscripcionRepository.vigentesDe(any(), any())).thenReturn(List.of(vigente));

        int canceladas = suscripcionService.cancelar(lector);

        assertEquals(1, canceladas);
        assertNotNull(vigente.getFechaCancelacion());
        assertFalse(lector.isPremium());
        verify(usuarioRepository).save(lector);
    }
}
