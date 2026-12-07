package com.example.ejemplodemo.dto.suscripcion;

import com.example.ejemplodemo.Service.SuscripcionService;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

// Formulario del checkout (pago simulado). Las reglas de la tarjeta las revisa PasarelaPagoSimulada
@Getter
@Setter
public class PagoForm {

    @NotNull(message = "Elige por cuántos meses quieres suscribirte.")
    @Min(value = 1, message = "La suscripción mínima es de 1 mes.")
    @Max(value = SuscripcionService.MESES_MAX_COMPRA, message = "Puedes contratar como máximo 12 meses por compra.")
    private Integer meses = 1;

    @NotBlank(message = "Escribe el nombre que aparece en la tarjeta.")
    @Size(max = 60, message = "El nombre del titular admite como máximo 60 caracteres.")
    private String titular;

    @NotBlank(message = "Ingresa el número de la tarjeta.")
    @Size(max = 23, message = "El número de tarjeta no es válido.")
    private String numeroTarjeta;

    @NotBlank(message = "Ingresa la fecha de vencimiento (MM/AA).")
    @Size(max = 5, message = "Usa el formato MM/AA.")
    private String vencimiento;

    @NotBlank(message = "Ingresa el código de seguridad.")
    @Size(max = 4, message = "El código de seguridad tiene 3 o 4 dígitos.")
    private String cvv;

    @AssertTrue(message = "Debes aceptar los términos de la suscripción.")
    private boolean aceptaTerminos;

    public DatosTarjeta tarjeta() {
        return new DatosTarjeta(titular, numeroTarjeta, vencimiento, cvv);
    }

    // Al volver a mostrar el formulario con errores, los datos sensibles no se devuelven a la página
    public void olvidarDatosSensibles() {
        numeroTarjeta = null;
        cvv = null;
    }
}
