package com.example.ejemplodemo.Service;

import com.example.ejemplodemo.Repository.ConteoPorAcceso;
import com.example.ejemplodemo.Repository.SuscripcionRepository;
import com.example.ejemplodemo.Repository.TotalesSuscripcion;
import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.Tendencia;
import com.example.ejemplodemo.dto.suscripcion.DatosTarjeta;
import com.example.ejemplodemo.dto.suscripcion.OpcionPlan;
import com.example.ejemplodemo.dto.suscripcion.PlanPorAcceso;
import com.example.ejemplodemo.dto.suscripcion.ResumenSuscripciones;
import com.example.ejemplodemo.dto.suscripcion.SerieIngresos;
import com.example.ejemplodemo.model.OrigenSuscripcion;
import com.example.ejemplodemo.model.Suscripcion;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Suscripciones Premium: el método es real (periodos con inicio y fin, extensiones que se acumulan,
 * regalos del administrador, cancelaciones, comprobantes y estadísticas) y solo el cobro es simulado
 * (ver PasarelaPagoSimulada). El Premium vence solo: Usuario.isPremium() compara premiumHasta con la hora actual.
 */
@Service
public class SuscripcionService {

    // Precio de lista del plan Premium por mes, en soles
    public static final BigDecimal PRECIO_MENSUAL = new BigDecimal("34.90");
    public static final int MESES_MAX_COMPRA = 12;
    public static final int MESES_MAX_REGALO = 24;
    // Premium que se puede acumular por adelantado sumando compras y regalos
    public static final int MESES_MAX_ACUMULADOS = 36;
    private static final int MESES_GRAFICO = 6;
    private static final int MESES_MIGRACION = 1;

    private static final String[] MESES_CORTOS = {"Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"};
    private static final String CARACTERES_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final DateTimeFormatter FECHA_CODIGO = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter FECHA_MENSAJE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SuscripcionRepository suscripcionRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasarelaPagoSimulada pasarela;
    private final SecureRandom aleatorio = new SecureRandom();

    public SuscripcionService(SuscripcionRepository suscripcionRepository,
                              UsuarioRepository usuarioRepository,
                              PasarelaPagoSimulada pasarela) {
        this.suscripcionRepository = suscripcionRepository;
        this.usuarioRepository = usuarioRepository;
        this.pasarela = pasarela;
    }

    // ---------- Precios ----------

    // Descuento por contratar varios meses de una vez
    public static int descuentoPara(int meses) {
        if (meses >= 12) {
            return 20;
        }
        if (meses >= 6) {
            return 10;
        }
        return meses >= 3 ? 5 : 0;
    }

    public static BigDecimal precioMensualPara(int meses) {
        BigDecimal factor = BigDecimal.valueOf(100L - descuentoPara(meses)).movePointLeft(2);
        return PRECIO_MENSUAL.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    public OpcionPlan opcion(int meses, LocalDateTime inicio) {
        BigDecimal mensual = precioMensualPara(meses);
        return new OpcionPlan(meses, descuentoPara(meses), PRECIO_MENSUAL, mensual,
                mensual.multiply(BigDecimal.valueOf(meses)), inicio, inicio.plusMonths(meses));
    }

    // Todas las duraciones que se pueden comprar, con fechas calculadas para este usuario
    public List<OpcionPlan> opciones(Usuario usuario) {
        LocalDateTime inicio = inicioPara(usuario);
        return IntStream.rangeClosed(1, MESES_MAX_COMPRA).mapToObj(meses -> opcion(meses, inicio)).toList();
    }

    // Si ya es Premium, lo nuevo empieza cuando termina lo que tiene (los meses se suman, no se pisan)
    public LocalDateTime inicioPara(Usuario usuario) {
        LocalDateTime ahora = LocalDateTime.now();
        return usuario != null && usuario.isPremium() ? usuario.getPremiumHasta() : ahora;
    }

    // ---------- Compra, regalo y cancelación ----------

    @Transactional
    public Suscripcion pagar(Usuario comprador, int meses, DatosTarjeta tarjeta) {
        Usuario usuario = recargar(comprador);
        exigirPlan(usuario, "Las cuentas de administrador no necesitan un plan: ya tienen acceso a todo el catálogo.");
        if (meses < 1 || meses > MESES_MAX_COMPRA) {
            throw new ReglaNegocioException("meses", "Elige entre 1 y " + MESES_MAX_COMPRA + " meses.");
        }
        OpcionPlan plan = opcion(meses, inicioPara(usuario));
        validarAcumulado(usuario, plan.fin(), "meses");

        PasarelaPagoSimulada.Cargo cargo = pasarela.cobrar(tarjeta, plan.total());

        Suscripcion suscripcion = nueva(usuario, OrigenSuscripcion.PAGO, plan);
        suscripcion.setPrecioMensual(plan.precioMensual());
        suscripcion.setDescuento(plan.descuento());
        suscripcion.setMontoTotal(plan.total());
        suscripcion.setMarcaTarjeta(cargo.marca());
        suscripcion.setUltimosDigitos(cargo.ultimosDigitos());
        return activar(usuario, suscripcion);
    }

    // Meses de Premium sin costo que otorga un administrador (se suman a los que el usuario ya tenga)
    @Transactional
    public Suscripcion regalar(Usuario beneficiario, int meses, Usuario administrador) {
        Usuario usuario = recargar(beneficiario);
        exigirPlan(usuario, "Las cuentas de administrador no tienen plan, así que no se les puede regalar Premium.");
        if (meses < 1 || meses > MESES_MAX_REGALO) {
            throw new ReglaNegocioException("mesesRegalo", "Puedes regalar entre 1 y " + MESES_MAX_REGALO + " meses.");
        }
        OpcionPlan plan = opcion(meses, inicioPara(usuario));
        validarAcumulado(usuario, plan.fin(), "mesesRegalo");

        Suscripcion suscripcion = nueva(usuario, OrigenSuscripcion.REGALO, plan);
        suscripcion.setPrecioMensual(BigDecimal.ZERO);
        suscripcion.setDescuento(100);
        suscripcion.setMontoTotal(BigDecimal.ZERO);
        suscripcion.setOtorgadaPor(administrador);
        return activar(usuario, suscripcion);
    }

    // Termina el Premium de inmediato (el vigente y los meses ya programados). Devuelve cuántas suscripciones canceló
    @Transactional
    public int cancelar(Usuario afectado) {
        Usuario usuario = recargar(afectado);
        LocalDateTime ahora = LocalDateTime.now();
        List<Suscripcion> vigentes = suscripcionRepository.vigentesDe(usuario, ahora);
        vigentes.forEach(suscripcion -> suscripcion.setFechaCancelacion(ahora));
        if (usuario.getPremiumHasta() != null && usuario.getPremiumHasta().isAfter(ahora)) {
            usuario.setPremiumHasta(ahora);
            usuarioRepository.save(usuario);
        }
        afectado.setPremiumHasta(usuario.getPremiumHasta());
        return vigentes.size();
    }

    // Bases anteriores guardaban el plan como texto fijo y sin fecha de fin: se les da un mes de cortesía
    @Transactional
    public void migrarPremiumAntiguo(List<Long> idsUsuarios) {
        usuarioRepository.findAllById(idsUsuarios).stream()
                .filter(Usuario::isTienePlan)
                .forEach(usuario -> {
                    Suscripcion suscripcion = nueva(usuario, OrigenSuscripcion.REGALO, opcion(MESES_MIGRACION, LocalDateTime.now()));
                    suscripcion.setDescuento(100);
                    activar(usuario, suscripcion);
                });
    }

    // ---------- Consultas ----------

    public List<Suscripcion> historial(Usuario usuario) {
        return suscripcionRepository.findByUsuarioOrderByFechaRegistroDesc(usuario);
    }

    // Comprobante de una suscripción del propio usuario (404 si es de otra persona)
    public Suscripcion comprobante(Long id, Usuario usuario) {
        return suscripcionRepository.findByIdAndUsuario(id, usuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comprobante no encontrado."));
    }

    public List<Suscripcion> ultimas() {
        return suscripcionRepository.findTop10ByOrderByFechaRegistroDescIdDesc();
    }

    public List<Usuario> porVencer() {
        LocalDateTime ahora = LocalDateTime.now();
        return usuarioRepository.premiumQueVencen(TipoAcceso.ADMINISTRADOR, ahora, ahora.plusDays(Usuario.DIAS_AVISO_VENCIMIENTO));
    }

    // ---------- Estadísticas ----------

    public ResumenSuscripciones resumen(Periodo periodo) {
        LocalDate hoy = LocalDate.now();
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime desde = periodo.desde(hoy);
        LocalDateTime hasta = hoy.plusDays(1).atStartOfDay();

        Map<TipoAcceso, Long> totales = porAcceso(usuarioRepository.contarConPlanPorAcceso(TipoAcceso.ADMINISTRADOR));
        Map<TipoAcceso, Long> premium = porAcceso(usuarioRepository.contarPremiumPorAcceso(TipoAcceso.ADMINISTRADOR, ahora));
        List<PlanPorAcceso> planes = List.of(TipoAcceso.LECTOR, TipoAcceso.ESCRITOR).stream()
                .map(acceso -> new PlanPorAcceso(acceso, premium.getOrDefault(acceso, 0L), totales.getOrDefault(acceso, 0L)))
                .toList();

        Map<OrigenSuscripcion, TotalesSuscripcion> actual = porOrigen(suscripcionRepository.totalesPorOrigen(desde, hasta));
        Map<OrigenSuscripcion, TotalesSuscripcion> anterior = periodo.esHistorico() ? Map.of()
                : porOrigen(suscripcionRepository.totalesPorOrigen(periodo.desdeAnterior(hoy), desde));

        long pagadas = total(actual.get(OrigenSuscripcion.PAGO));
        BigDecimal ingresos = monto(actual.get(OrigenSuscripcion.PAGO));
        Tendencia tendenciaPagadas = periodo.esHistorico() ? null
                : new Tendencia(pagadas, total(anterior.get(OrigenSuscripcion.PAGO)));
        Tendencia tendenciaIngresos = periodo.esHistorico() ? null
                : new Tendencia(centimos(ingresos), centimos(monto(anterior.get(OrigenSuscripcion.PAGO))));

        return new ResumenSuscripciones(periodo,
                planes.stream().mapToLong(PlanPorAcceso::premium).sum(),
                planes.stream().mapToLong(PlanPorAcceso::total).sum(),
                planes,
                pagadas, tendenciaPagadas,
                total(actual.get(OrigenSuscripcion.REGALO)), meses(actual.get(OrigenSuscripcion.REGALO)),
                ingresos, tendenciaIngresos,
                meses(actual.get(OrigenSuscripcion.PAGO)));
    }

    // Ingresos de los últimos meses (incluido el actual), para el gráfico de barras
    public SerieIngresos ingresosPorMes() {
        YearMonth actual = YearMonth.now();
        YearMonth primero = actual.minusMonths(MESES_GRAFICO - 1L);
        Map<YearMonth, BigDecimal> montos = new LinkedHashMap<>();
        Map<YearMonth, Long> compras = new HashMap<>();
        for (int i = 0; i < MESES_GRAFICO; i++) {
            montos.put(primero.plusMonths(i), BigDecimal.ZERO);
        }
        for (Suscripcion s : suscripcionRepository.findByOrigenAndFechaRegistroGreaterThanEqual(
                OrigenSuscripcion.PAGO, primero.atDay(1).atStartOfDay())) {
            YearMonth mes = YearMonth.from(s.getFechaRegistro());
            if (montos.containsKey(mes)) {
                montos.merge(mes, s.getMontoTotal(), BigDecimal::add);
                compras.merge(mes, 1L, Long::sum);
            }
        }
        List<String> etiquetas = new ArrayList<>();
        List<Long> cantidades = new ArrayList<>();
        montos.keySet().forEach(mes -> {
            etiquetas.add(MESES_CORTOS[mes.getMonthValue() - 1] + " " + String.valueOf(mes.getYear()).substring(2));
            cantidades.add(compras.getOrDefault(mes, 0L));
        });
        return new SerieIngresos(etiquetas, new ArrayList<>(montos.values()), cantidades);
    }

    // ---------- Apoyo ----------

    private Usuario recargar(Usuario usuario) {
        if (usuario == null || usuario.getId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado.");
        }
        return usuarioRepository.findById(usuario.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado."));
    }

    private static void exigirPlan(Usuario usuario, String mensaje) {
        if (!usuario.isTienePlan()) {
            throw new ReglaNegocioException(mensaje);
        }
    }

    private static void validarAcumulado(Usuario usuario, LocalDateTime fin, String campo) {
        LocalDateTime limite = LocalDateTime.now().plusMonths(MESES_MAX_ACUMULADOS).plusDays(1);
        if (fin.isAfter(limite)) {
            String vigente = usuario.isPremium() ? "Ya tiene Premium hasta el " + usuario.getPremiumHasta().format(FECHA_MENSAJE) + ". " : "";
            throw new ReglaNegocioException(campo, vigente + "Se pueden acumular como máximo "
                    + MESES_MAX_ACUMULADOS + " meses de Premium por adelantado.");
        }
    }

    private Suscripcion nueva(Usuario usuario, OrigenSuscripcion origen, OpcionPlan plan) {
        Suscripcion suscripcion = new Suscripcion();
        suscripcion.setUsuario(usuario);
        suscripcion.setOrigen(origen);
        suscripcion.setMeses(plan.meses());
        suscripcion.setFechaInicio(plan.inicio());
        suscripcion.setFechaFin(plan.fin());
        suscripcion.setFechaRegistro(LocalDateTime.now());
        suscripcion.setCodigoOperacion(codigoNuevo());
        return suscripcion;
    }

    private Suscripcion activar(Usuario usuario, Suscripcion suscripcion) {
        Suscripcion guardada = suscripcionRepository.save(suscripcion);
        usuario.setPremiumHasta(suscripcion.getFechaFin());
        usuarioRepository.save(usuario);
        return guardada;
    }

    // Número de operación legible para el comprobante: CL-AAAAMMDD-XXXXXX
    private String codigoNuevo() {
        String codigo;
        do {
            StringBuilder sufijo = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                sufijo.append(CARACTERES_CODIGO.charAt(aleatorio.nextInt(CARACTERES_CODIGO.length())));
            }
            codigo = "CL-" + LocalDate.now().format(FECHA_CODIGO) + "-" + sufijo;
        } while (suscripcionRepository.existsByCodigoOperacion(codigo));
        return codigo;
    }

    private static Map<TipoAcceso, Long> porAcceso(List<ConteoPorAcceso> conteos) {
        Map<TipoAcceso, Long> mapa = new EnumMap<>(TipoAcceso.class);
        conteos.forEach(conteo -> mapa.put(conteo.getAcceso(), conteo.getTotal()));
        return mapa;
    }

    private static Map<OrigenSuscripcion, TotalesSuscripcion> porOrigen(List<TotalesSuscripcion> filas) {
        Map<OrigenSuscripcion, TotalesSuscripcion> mapa = new EnumMap<>(OrigenSuscripcion.class);
        filas.forEach(fila -> mapa.put(fila.getOrigen(), fila));
        return mapa;
    }

    private static long total(TotalesSuscripcion fila) {
        return fila == null ? 0 : fila.getTotal();
    }

    private static long meses(TotalesSuscripcion fila) {
        return fila == null || fila.getMeses() == null ? 0 : fila.getMeses();
    }

    private static BigDecimal monto(TotalesSuscripcion fila) {
        return fila == null || fila.getMonto() == null ? BigDecimal.ZERO : fila.getMonto();
    }

    private static long centimos(BigDecimal monto) {
        return monto.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
