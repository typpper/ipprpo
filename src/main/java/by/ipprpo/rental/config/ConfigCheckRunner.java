package by.ipprpo.rental.config;

import by.ipprpo.rental.metrics.MetricsConfig;
import by.ipprpo.rental.model.Bicycle;
import by.ipprpo.rental.model.BicycleStatus;
import by.ipprpo.rental.model.Customer;
import by.ipprpo.rental.repository.InMemoryRentalRepository;
import by.ipprpo.rental.repository.RentalRepository;
import by.ipprpo.rental.service.RentalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Точка входа для автоматической проверки конфигурации в Jenkins.
 * Загружает настройки, проверяет секрет и демонстрирует работу лимита аренд.
 */
public final class ConfigCheckRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ConfigCheckRunner.class);

    private ConfigCheckRunner() {
    }

    /**
     * Запускает проверку конфигурации и поведения приложения.
     *
     * @param args аргументы командной строки (не используются)
     */
    public static void main(String[] args) {
        ApplicationConfig config = ApplicationConfig.load();

        RentalRepository repository = new InMemoryRentalRepository();
        MetricsConfig metrics = new MetricsConfig();
        RentalService service = new RentalService(repository, metrics, config);

        Customer customer = new Customer(1, "Testoviy klient");
        for (int i = 1; i <= config.getMaxActiveRentals() + 1; i++) {
            Bicycle bike = new Bicycle(100 + i, "Bike-" + i, BicycleStatus.AVAILABLE);
            try {
                service.createRental(customer, bike);
                LOG.info("Proverka konfiguracii: arenda #{} uspechno cozdana", i);
            } catch (IllegalStateException e) {
                LOG.warn("Proverka konfiguracii: arenda #{} otklonena: {}", i, e.getMessage());
            }
        }

        if ("test".equals(config.getEnvironment()) && !config.hasSecretToken()) {
            throw new ConfigurationException("Secret ne byl peredan v test-okruzhenie");
        }

        LOG.info("CONFIG CHECK SUCCESS: env={}, limit={}, secretConfigured={}",
                config.getEnvironment(), config.getMaxActiveRentals(), config.hasSecretToken());
    }
}