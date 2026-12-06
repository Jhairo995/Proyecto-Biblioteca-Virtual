package com.example.ejemplodemo.config;

import org.apache.commons.logging.Log;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detecta en qué puerto local escucha MySQL/MariaDB para que la aplicación arranque sin configurar nada.
 * XAMPP usa 3306 por defecto, pero en muchas instalaciones queda en 3307 (cuando 3306 ya estaba ocupado).
 * <p>
 * Solo actúa si la variable DB_PORT no está definida y la conexión apunta a este equipo
 * (en Docker y Kubernetes la URL apunta a otro servidor, así que no hace nada).
 * Si 3306 no responde pero 3307 sí, usa 3307. Se desactiva con app.db.detectar-puerto=false.
 */
public class PuertoBaseDatosLocal implements EnvironmentPostProcessor, Ordered {

    static final int PUERTO_POR_DEFECTO = 3306;
    static final List<Integer> PUERTOS_CANDIDATOS = List.of(PUERTO_POR_DEFECTO, 3307);

    private static final String PROPIEDAD_PUERTO = "DB_PORT";
    private static final Set<String> HOSTS_LOCALES = Set.of("localhost", "127.0.0.1");
    private static final Pattern URL_MYSQL = Pattern.compile("^jdbc:(?:mysql|mariadb)://([^:/?]+)(?::(\\d+))?/.*");
    private static final int ESPERA_MS = 300;

    private final Log log;

    public PuertoBaseDatosLocal(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(PuertoBaseDatosLocal.class);
    }

    // Se ejecuta después de cargar application.properties y los perfiles
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment entorno, SpringApplication aplicacion) {
        if (entorno.containsProperty(PROPIEDAD_PUERTO)
                || !entorno.getProperty("app.db.detectar-puerto", Boolean.class, true)) {
            return;
        }
        Optional<String> host = hostLocalConPuertoPorDefecto(entorno.getProperty("spring.datasource.url"));
        if (host.isEmpty()) {
            return;
        }
        Optional<Integer> puerto = primerPuertoAbierto(candidato -> estaAbierto(host.get(), candidato));
        if (puerto.isEmpty()) {
            log.warn("No se detectó MySQL/MariaDB en " + host.get() + " (puertos " + PUERTOS_CANDIDATOS
                    + "). Inicia MySQL desde el panel de XAMPP o define DB_HOST y DB_PORT.");
            return;
        }
        if (puerto.get() != PUERTO_POR_DEFECTO) {
            entorno.getPropertySources().addFirst(new MapPropertySource("puertoBaseDatosDetectado",
                    Map.of(PROPIEDAD_PUERTO, String.valueOf(puerto.get()))));
            log.info("MySQL/MariaDB detectado en " + host.get() + ":" + puerto.get()
                    + " (el puerto " + PUERTO_POR_DEFECTO + " no responde).");
        }
    }

    // Devuelve el host si la URL es de MySQL/MariaDB local y usa el puerto por defecto (o no indica puerto)
    static Optional<String> hostLocalConPuertoPorDefecto(String url) {
        if (url == null) {
            return Optional.empty();
        }
        Matcher partes = URL_MYSQL.matcher(url);
        if (!partes.matches() || !HOSTS_LOCALES.contains(partes.group(1).toLowerCase(Locale.ROOT))) {
            return Optional.empty();
        }
        String puerto = partes.group(2);
        return puerto == null || Integer.parseInt(puerto) == PUERTO_POR_DEFECTO
                ? Optional.of(partes.group(1))
                : Optional.empty();
    }

    static Optional<Integer> primerPuertoAbierto(IntPredicate abierto) {
        return PUERTOS_CANDIDATOS.stream().filter(abierto::test).findFirst();
    }

    private static boolean estaAbierto(String host, int puerto) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, puerto), ESPERA_MS);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
