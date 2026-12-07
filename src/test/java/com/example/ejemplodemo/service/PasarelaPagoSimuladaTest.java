package com.example.ejemplodemo.service;

import com.example.ejemplodemo.Service.PasarelaPagoSimulada;
import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.dto.suscripcion.DatosTarjeta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.*;

// Pasarela simulada: valida la tarjeta como lo haría una real, pero nunca cobra dinero
class PasarelaPagoSimuladaTest {

    private static final BigDecimal MONTO = new BigDecimal("34.90");
    private static final String VENCE = YearMonth.now().plusYears(2).format(DateTimeFormatter.ofPattern("MM/yy"));

    private final PasarelaPagoSimulada pasarela = new PasarelaPagoSimulada();

    private static DatosTarjeta tarjeta(String numero, String vencimiento, String cvv) {
        return new DatosTarjeta("Ana Torres", numero, vencimiento, cvv);
    }

    private String campoDelError(DatosTarjeta datos) {
        return assertThrows(ReglaNegocioException.class, () -> pasarela.cobrar(datos, MONTO)).getCampo();
    }

    @Test
    @DisplayName("La tarjeta de prueba se aprueba y solo devuelve la marca y los últimos 4 dígitos")
    void tarjetaAprobada() {
        PasarelaPagoSimulada.Cargo cargo = pasarela.cobrar(tarjeta("4242 4242 4242 4242", VENCE, "123"), MONTO);

        assertEquals("Visa", cargo.marca());
        assertEquals("4242", cargo.ultimosDigitos());
    }

    @Test
    @DisplayName("Reconoce Mastercard y American Express (CVV de 4 dígitos)")
    void otrasMarcas() {
        assertEquals("Mastercard", pasarela.cobrar(tarjeta("5555 5555 5555 4444", VENCE, "123"), MONTO).marca());
        assertEquals("American Express", pasarela.cobrar(tarjeta("3782 822463 10005", VENCE, "1234"), MONTO).marca());
        assertEquals("cvv", campoDelError(tarjeta("378282246310005", VENCE, "123")));
    }

    @Test
    @DisplayName("La tarjeta de rechazo simula fondos insuficientes")
    void tarjetaRechazada() {
        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> pasarela.cobrar(tarjeta(PasarelaPagoSimulada.TARJETA_RECHAZADA, VENCE, "123"), MONTO));

        assertEquals("numeroTarjeta", ex.getCampo());
        assertTrue(ex.getMessage().contains("rechazó"));
    }

    @Test
    @DisplayName("Rechaza números que no pasan el algoritmo de Luhn")
    void numeroInvalido() {
        assertEquals("numeroTarjeta", campoDelError(tarjeta("4242 4242 4242 4241", VENCE, "123")));
        assertEquals("numeroTarjeta", campoDelError(tarjeta("1234", VENCE, "123")));
    }

    @Test
    @DisplayName("Rechaza tarjetas vencidas o con fecha mal escrita")
    void vencimientoInvalido() {
        String vencida = YearMonth.now().minusMonths(1).format(DateTimeFormatter.ofPattern("MM/yy"));
        assertEquals("vencimiento", campoDelError(tarjeta("4242424242424242", vencida, "123")));
        assertEquals("vencimiento", campoDelError(tarjeta("4242424242424242", "13/30", "123")));
    }

    @Test
    @DisplayName("Exige el nombre del titular con solo letras")
    void titularInvalido() {
        DatosTarjeta datos = new DatosTarjeta("A1", "4242424242424242", VENCE, "123");
        assertEquals("titular", campoDelError(datos));
    }

    @Test
    @DisplayName("Al registrar los datos de la tarjeta nunca se muestran el número completo ni el CVV")
    void noExponeDatosSensibles() {
        String texto = tarjeta("4242424242424242", VENCE, "987").toString();

        assertFalse(texto.contains("4242424242424242"));
        assertFalse(texto.contains("987"));
    }
}
