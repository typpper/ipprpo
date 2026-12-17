package by.ipprpo.rental.config;

/**
 * Исключение, возникающее при ошибках загрузки или проверки конфигурации.
 */
public class ConfigurationException extends RuntimeException {

    /**
     * Создаёт исключение с сообщением.
     *
     * @param message описание ошибки конфигурации
     */
    public ConfigurationException(String message) {
        super(message);
    }

    /**
     * Создаёт исключение с сообщением и причиной.
     *
     * @param message описание ошибки конфигурации
     * @param cause   исходная причина
     */
    public ConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}