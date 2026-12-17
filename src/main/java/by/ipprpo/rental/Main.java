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

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Точка входа приложения аренды велосипедов.
 */
public class Main {

    /**
     * Запускает приложение с конфигурацией из -Dapp.config или APP_CONFIG.
     *
     * @param args аргументы командной строки
     * @throws IOException при ошибке запуска HTTP-сервера метрик
     */
    public static void main(String[] args) throws IOException {
        ApplicationConfig config = ApplicationConfig.load();
        MetricsConfig metrics = new MetricsConfig();
        RentalRepository repository = new InMemoryRentalRepository();
        RentalService rentalService = new RentalService(repository, metrics, config);

        startMetricsServer(metrics, config.getMetricsPort());

        Customer customer = new Customer(1, "Ivan");
        for (int i = 1; i <= config.getMaxActiveRentals() + 1; i++) {
            Bicycle bike = new Bicycle(100 + i, "Stels-" + i, BicycleStatus.AVAILABLE);
            try {
                rentalService.createRental(customer, bike);
                System.out.println("Arenda sozdana: " + bike.getModel());
            } catch (IllegalStateException e) {
                System.out.println("Otkaz dlya " + bike.getModel() + ": " + e.getMessage());
            }
        }
    }

    private static void startMetricsServer(MetricsConfig metrics, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/metrics", httpExchange -> {
            String response = metrics.getRegistry().scrape();
            httpExchange.getResponseHeaders().set("Content-Type", "text/plain; version=0.0.4; charset=utf-8");
            httpExchange.sendResponseHeaders(200, response.getBytes().length);
            try (OutputStream os = httpExchange.getResponseBody()) {
                os.write(response.getBytes());
            }
        });
        server.setExecutor(Executors.newSingleThreadExecutor());
        server.start();
        System.out.println("Сервер метрик запущен на http://localhost:" + port + "/metrics");
    }
}