package by.ipprpo.rental.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.prometheus.PrometheusConfig;
import io.micrometer.prometheus.PrometheusMeterRegistry;

public class MetricsConfig {

    private final PrometheusMeterRegistry registry;

    private final Counter totalOperations;
    private final Counter successfulOperations;
    private final Counter errorOperations;

    private final Counter bicycleRentalsTotal;
    private final Counter bicycleRentalErrorsTotal;

    private final Counter rentalLimitExceededTotal;

    public MetricsConfig() {
        this.registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);

        this.totalOperations = Counter.builder("application_operations_total")
                .description("Общее количество операций")
                .register(registry);

        this.successfulOperations = Counter.builder("application_operations_success_total")
                .description("Количество успешных операций")
                .register(registry);

        this.errorOperations = Counter.builder("application_operations_error_total")
                .description("Количество ошибочных операций")
                .register(registry);

        this.bicycleRentalsTotal = Counter.builder("bicycle_rentals_total")
                .description("Общее количество успешных аренд велосипедов")
                .register(registry);

        this.bicycleRentalErrorsTotal = Counter.builder("bicycle_rental_errors_total")
                .description("Количество отказов при аренде велосипеда")
                .register(registry);

        this.rentalLimitExceededTotal = Counter.builder("rental_limit_exceeded_total")
                .description("Количество отказов из-за превышения лимита активных аренд")
                .register(registry);
    }

    public void incrementTotalOperations() { totalOperations.increment(); }
    public void incrementSuccessfulOperations() { successfulOperations.increment(); }
    public void incrementErrorOperations() { errorOperations.increment(); }
    public void incrementBicycleRentals() { bicycleRentalsTotal.increment(); }
    public void incrementBicycleRentalErrors() { bicycleRentalErrorsTotal.increment(); }
    /**
     * Увеличивает счётчик отказов по лимиту активных аренд.
     */
    public void incrementRentalLimitExceeded() {
        rentalLimitExceededTotal.increment();
    }

    public PrometheusMeterRegistry getRegistry() {
        return registry;
    }
}