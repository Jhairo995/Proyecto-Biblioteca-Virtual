package com.example.ejemplodemo.Service;

import com.example.ejemplodemo.dto.suscripcion.DatosTarjeta;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pasarela de pago de mentira (proyecto académico): valida la tarjeta como lo haría una real
 * (algoritmo de Luhn, marca, vencimiento y CVV) pero no cobra nada ni se conecta a ningún banco.
 * Igual que en el modo de pruebas de las pasarelas reales, una tarjeta concreta simula un pago rechazado.
 */
@Component
public class PasarelaPagoSimulada {

    // Tarjetas de prueba que se muestran en el checkout
    public static final String TARJETA_APROBADA = "4242424242424242";
    public static final String TARJETA_RECHAZADA = "4000000000000002";

    private static final Pattern PATRON_TITULAR = Pattern.compile("^[\\p{L} .'-]{3,60}$");
    private static final Pattern PATRON_VENCIMIENTO = Pattern.compile("^(0[1-9]|1[0-2])/(\\d{2})$");
    private static final Pattern SOLO_DIGITOS = Pattern.compile("\\d{13,19}");
    private static final int ANIOS_VIGENCIA_MAX = 20;

    // Resultado de un cobro aprobado: lo único de la tarjeta que se conserva
    public record Cargo(String marca, String ultimosDigitos) {
    }

    public Cargo cobrar(DatosTarjeta tarjeta, BigDecimal monto) {
        if (monto == null || monto.signum() <= 0) {
            throw new ReglaNegocioException("El monto a cobrar no es válido.");
        }
        String titular = tarjeta.titular() == null ? "" : tarjeta.titular().trim();
        if (!PATRON_TITULAR.matcher(titular).matches()) {
            throw new ReglaNegocioException("titular", "Escribe el nombre del titular tal como aparece en la tarjeta (solo letras).");
        }

        String numero = normalizarNumero(tarjeta.numero());
        if (!SOLO_DIGITOS.matcher(numero).matches() || !pasaLuhn(numero)) {
            throw new ReglaNegocioException("numeroTarjeta", "El número de tarjeta no es válido. Revísalo e inténtalo de nuevo.");
        }
        String marca = marcaDe(numero);
        if (marca == null) {
            throw new ReglaNegocioException("numeroTarjeta", "Tarjeta no admitida. Aceptamos Visa, Mastercard y American Express.");
        }

        validarVencimiento(tarjeta.vencimiento());

        String cvv = tarjeta.cvv() == null ? "" : tarjeta.cvv().trim();
        int digitosCvv = "American Express".equals(marca) ? 4 : 3;
        if (!cvv.matches("\\d{" + digitosCvv + "}")) {
            throw new ReglaNegocioException("cvv", "El código de seguridad debe tener " + digitosCvv + " dígitos.");
        }

        if (TARJETA_RECHAZADA.equals(numero)) {
            throw new ReglaNegocioException("numeroTarjeta",
                    "Tu banco rechazó el pago (fondos insuficientes). No se realizó ningún cobro: prueba con otra tarjeta.");
        }
        return new Cargo(marca, numero.substring(numero.length() - 4));
    }

    // Admite el número con espacios o guiones, como lo escribe la gente
    static String normalizarNumero(String numero) {
        return numero == null ? "" : numero.replaceAll("[\\s-]", "");
    }

    // Dígito verificador de las tarjetas (ISO/IEC 7812)
    static boolean pasaLuhn(String numero) {
        int suma = 0;
        boolean duplicar = false;
        for (int i = numero.length() - 1; i >= 0; i--) {
            int digito = numero.charAt(i) - '0';
            if (duplicar) {
                digito *= 2;
                if (digito > 9) {
                    digito -= 9;
                }
            }
            suma += digito;
            duplicar = !duplicar;
        }
        return suma % 10 == 0;
    }

    static String marcaDe(String numero) {
        if (numero.startsWith("4") && (numero.length() == 13 || numero.length() == 16 || numero.length() == 19)) {
            return "Visa";
        }
        if ((numero.startsWith("34") || numero.startsWith("37")) && numero.length() == 15) {
            return "American Express";
        }
        if (numero.length() == 16) {
            int prefijo2 = Integer.parseInt(numero.substring(0, 2));
            int prefijo4 = Integer.parseInt(numero.substring(0, 4));
            if ((prefijo2 >= 51 && prefijo2 <= 55) || (prefijo4 >= 2221 && prefijo4 <= 2720)) {
                return "Mastercard";
            }
        }
        return null;
    }

    private static void validarVencimiento(String vencimiento) {
        Matcher partes = PATRON_VENCIMIENTO.matcher(vencimiento == null ? "" : vencimiento.trim());
        if (!partes.matches()) {
            throw new ReglaNegocioException("vencimiento", "Usa el formato MM/AA para la fecha de vencimiento.");
        }
        YearMonth vence = YearMonth.of(2000 + Integer.parseInt(partes.group(2)), Integer.parseInt(partes.group(1)));
        YearMonth actual = YearMonth.now();
        if (vence.isBefore(actual)) {
            throw new ReglaNegocioException("vencimiento", "La tarjeta está vencida.");
        }
        if (vence.isAfter(actual.plusYears(ANIOS_VIGENCIA_MAX))) {
            throw new ReglaNegocioException("vencimiento", "La fecha de vencimiento no es válida.");
        }
    }
}
