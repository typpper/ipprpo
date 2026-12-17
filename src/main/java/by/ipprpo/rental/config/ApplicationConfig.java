package by.ipprpo.rental.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Загружает, проверяет и предоставляет настройки приложения из внешнего
 * файла .properties, переменных окружения и системных свойств.
 */
public class ApplicationConfig {

    private static final Logger LOG = LoggerFactory.getLogger(ApplicationConfig.class);

    private static final Set<String> SUPPORTED_ENVIRONMENTS = Set.of("dev", "test");
    private static final String PROP_ENV = "app.environment";
    private static final String PROP_MAX_ACTIVE = "rental.max.active.limit";
    private static final String PROP_ALLOW_MULTIPLE = "rental.allow.multiple.per.customer";
    private static final String PROP_METRICS_PORT = "metrics.port";
    private static final int DEFAULT_METRICS_PORT = 8085;
    private static final String ENV_SECRET_TOKEN = "APP_SECRET_TOKEN";

    private final String environment;
    private final int maxActiveRentals;
    private final boolean allowMultiplePerCustomer;
    private final int metricsPort;
    private final String secretToken;

    /**
     * Создаёт конфигурацию из уже проверенных значений.
     */
    public ApplicationConfig(String environment,
                             int maxActiveRentals,
                             boolean allowMultiplePerCustomer,
                             int metricsPort,
                             String secretToken) {
        this.environment = environment;
        this.maxActiveRentals = maxActiveRentals;
        this.allowMultiplePerCustomer = allowMultiplePerCustomer;
        this.metricsPort = metricsPort;
        this.secretToken = secretToken;
    }

    /**
     * Загружает конфигурацию по пути из системного свойства {@code app.config}
     * или переменной окружения {@code APP_CONFIG}.
     * Приоритет: системное свойство выше переменной окружения.
     *
     * @return загруженная и проверенная конфигурация
     */
    public static ApplicationConfig load() {
        String configPath = System.getProperty("app.config");
        if (configPath == null || configPath.isBlank()) {
            configPath = System.getenv("APP_CONFIG");
        }
        if (configPath == null || configPath.isBlank()) {
            throw new ConfigurationException(
                    "Put k failu konfiguracii ne zadan. Ukazhite -Dapp.config=config/dev.properties или APP_CONFIG");
        }
        return loadFromFile(Path.of(configPath), System.getenv());
    }

    /**
     * Загружает конфигурацию из указанного файла с переданным окружением (для тестов).
     *
     * @param configPath путь к .properties файлу
     * @param env        переменные окружения (может быть null)
     * @return загруженная и проверенная конфигурация
     */
    public static ApplicationConfig loadFromFile(Path configPath, Map<String, String> env) {
        if (!Files.exists(configPath)) {
            throw new ConfigurationException("Fail konfiguracii ne naiden: " + configPath.toAbsolutePath());
        }
        if (!Files.isReadable(configPath)) {
            throw new ConfigurationException("Fail konfiguracii nedostupen dlya chteniya: "
                    + configPath.toAbsolutePath());
        }

        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(configPath)) {
            props.load(in);
        } catch (IOException e) {
            throw new ConfigurationException("Oshibka chteniya faila konfiguracii: " + configPath, e);
        }

        String environment = requireString(props, PROP_ENV);
        if (!SUPPORTED_ENVIRONMENTS.contains(environment)) {
            throw new ConfigurationException(
                    "Nepodderzhivaemoe okruzhenie: '" + environment + "'. Dopustimo: " + SUPPORTED_ENVIRONMENTS);
        }

        int maxActive = parsePositiveInt(props, PROP_MAX_ACTIVE, true);
        boolean allowMultiple = parseBoolean(props, PROP_ALLOW_MULTIPLE, true);
        int metricsPort = parsePositiveInt(props, PROP_METRICS_PORT, false);
        if (metricsPort == -1) {
            metricsPort = DEFAULT_METRICS_PORT;
            LOG.info("Parametr {} ne zadan, ispolzuetsya znachenie po umolchaniy: {}",
                    PROP_METRICS_PORT, DEFAULT_METRICS_PORT);
        }

        String secret = resolveSecretToken(props, env, environment);

        ApplicationConfig config = new ApplicationConfig(
                environment, maxActive, allowMultiple, metricsPort, secret);
        config.logLoadedSettings();
        return config;
    }

    private static String resolveSecretToken(Properties props, Map<String, String> env, String environment) {
        String secret = null;
        if (env != null) {
            secret = env.get(ENV_SECRET_TOKEN);
        }
        if (secret == null || secret.isBlank()) {
            secret = props.getProperty("app.secret.token");
        }
        if (secret == null || secret.isBlank()) {
            if ("test".equals(environment)) {
                throw new ConfigurationException(
                        "V okruzhenii test obyazatelen sekret " + ENV_SECRET_TOKEN +
                                " (peredayte cherez Jenkins Credentials)");
            }
            LOG.warn("Sekret {} ne zadan (okruzhenie {})", ENV_SECRET_TOKEN, environment);
            return null;
        }
        LOG.info("Sekret {} uspechno zagruzhen (dlina: {} simvolov)", ENV_SECRET_TOKEN, secret.length());
        return secret;
    }

    private static String requireString(Properties props, String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new ConfigurationException("Otsutstvuet obyazatelniy parametr: " + key);
        }
        return value.trim();
    }

    private static int parsePositiveInt(Properties props, String key, boolean mandatory) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            if (mandatory) {
                throw new ConfigurationException("Otsutstvuet obyazatelniy parametr: " + key);
            }
            return -1;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed <= 0) {
                throw new ConfigurationException("Parametr " + key + " dolzhen byt > 0, polucheno: " + parsed);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new ConfigurationException("Parametr " + key + " dolzhen byt celym chislom, polucheno: " + value);
        }
    }

    private static boolean parseBoolean(Properties props, String key, boolean mandatory) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            if (mandatory) {
                throw new ConfigurationException("Otsutstvuet obyazatelniy parametr: " + key);
            }
            return false;
        }
        String trimmed = value.trim().toLowerCase();
        if (!"true".equals(trimmed) && !"false".equals(trimmed)) {
            throw new ConfigurationException("Parametr " + key + " dolzhen byt true/false, polucheno: " + value);
        }
        return Boolean.parseBoolean(trimmed);
    }

    private void logLoadedSettings() {
        LOG.info("Konfiguraciya zagruchena: env={}, maxActiveRentals={}, " +
                        "allowMultiplePerCustomer={}, metricsPort={}",
                environment, maxActiveRentals, allowMultiplePerCustomer, metricsPort);
    }

    /** @return название окружения (dev/test) */
    public String getEnvironment() {
        return environment;
    }

    /** @return максимальное число активных аренд */
    public int getMaxActiveRentals() {
        return maxActiveRentals;
    }

    /** @return разрешено ли несколько активных аренд одному клиенту */
    public boolean isAllowMultiplePerCustomer() {
        return allowMultiplePerCustomer;
    }

    /** @return порт HTTP-сервера метрик */
    public int getMetricsPort() {
        return metricsPort;
    }

    /** @return секретный токен или null, если не задан */
    public String getSecretToken() {
        return secretToken;
    }

    /** @return true, если секрет задан */
    public boolean hasSecretToken() {
        return secretToken != null && !secretToken.isBlank();
    }
}