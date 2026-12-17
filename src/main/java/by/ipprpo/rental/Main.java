package by.ipprpo.rental;

import by.ipprpo.rental.config.ApplicationConfig;
import by.ipprpo.rental.metrics.MetricsConfig;
import by.ipprpo.rental.model.Bicycle;
import by.ipprpo.rental.model.BicycleStatus;
import by.ipprpo.rental.model.Customer;
import by.ipprpo.rental.repository.InMemoryRentalRepository;
import by.ipprpo.rental.repository.RentalRepository;
import by.ipprpo.rental.service.RentalService;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Точка входа приложения аренды велосипедов и smoke-теста развёртывания.
 */
public class Main {

    private static final Logger LOG = LoggerFactory.getLogger(Main.class);

    /**
     * Запускает демонстрационный сценарий. С аргументом --metrics-server
     * дополнительно поднимает HTTP-сервер метрик Prometheus.
     *
     * @param args аргументы командной строки
     * @throws IOException при ошибке запуска HTTP-сервера метрик
     */
    public static void main(String[] args) throws IOException {
        ApplicationConfig config = ApplicationConfig.load();

        LOG.info("DEPLOY_ENV={}", config.getEnvironment());
        LOG.info("DEPLOY_LIMIT={}", config.getMaxActiveRentals());
        LOG.info("DEPLOY_ALLOW_MULTIPLE={}", config.isAllowMultiplePerCustomer());
        LOG.info("DEPLOY_METRICS_PORT={}", config.getMetricsPort());
        LOG.info("DEPLOY_SECRET_CONFIGURED={}", config.hasSecretToken());

        RentalRepository repository = new InMemoryRentalRepository();
        MetricsConfig metrics = new MetricsConfig();
        RentalService service = new RentalService(repository, metrics, config);

        int totalBikes = config.getMaxActiveRentals() + 1;
        List<Bicycle> bikes = new ArrayList<>();
        for (int i = 1; i <= totalBikes; i++) {
            bikes.add(new Bicycle(100 + i, "Stels-" + i, BicycleStatus.AVAILABLE));
        }
        long available = bikes.stream()
                .filter(b -> b.getStatus() == BicycleStatus.AVAILABLE)
                .count();
        LOG.info("AVAILABLE_BIKES={}", available);

        int successfulRentals = 0;
        for (int i = 0; i < config.getMaxActiveRentals(); i++) {
            Customer customer = new Customer(i + 1, "Customer-" + (i + 1));
            service.createRental(customer, bikes.get(i));
            successfulRentals++;
        }
        LOG.info("SUCCESSFUL_RENTALS={}", successfulRentals);

        boolean limitTriggered = false;
        Customer extraCustomer = new Customer(999, "ExtraCustomer");
        Bicycle extraBike = bikes.get(config.getMaxActiveRentals());
        try {
            service.createRental(extraCustomer, extraBike);
        } catch (IllegalStateException e) {
            limitTriggered = true;
            LOG.warn("Expected limit rejection: {}", e.getMessage());
            LOG.info("LIMIT_REJECTION_TRIGGERED=true");
            LOG.info("LIMIT_REJECTION_MESSAGE={}", e.getMessage());
        }

        if (args.length > 0 && "--metrics-server".equals(args[0])) {
            startMetricsServer(metrics, config.getMetricsPort());
            LOG.info("METRICS_SERVER_STARTED port={}", config.getMetricsPort());
            return;
        }

        boolean ok = successfulRentals == config.getMaxActiveRentals() && limitTriggered;
        if (ok) {
            LOG.info("SMOKE_TEST_SUCCESS");
            System.exit(0);
        } else {
            LOG.error("SMOKE_TEST_FAILED");
            System.exit(1);
        }
    }

    private static void startMetricsServer(MetricsConfig metrics, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/metrics", httpExchange -> {
            String response = metrics.getRegistry().scrape();
            httpExchange.getResponseHeaders()
                    .set("Content-Type", "text/plain; version=0.0.4; charset=utf-8");
            httpExchange.sendResponseHeaders(200, response.getBytes().length);
            try (OutputStream os = httpExchange.getResponseBody()) {
                os.write(response.getBytes());
            }
        });
        server.setExecutor(Executors.newSingleThreadExecutor());
        server.start();
    }
}