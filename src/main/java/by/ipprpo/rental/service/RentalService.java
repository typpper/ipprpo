package by.ipprpo.rental.service;

import by.ipprpo.rental.config.ApplicationConfig;
import by.ipprpo.rental.metrics.MetricsConfig;
import by.ipprpo.rental.model.Bicycle;
import by.ipprpo.rental.model.BicycleStatus;
import by.ipprpo.rental.model.Customer;
import by.ipprpo.rental.model.Rental;
import by.ipprpo.rental.repository.RentalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Сервис аренды велосипедов. Содержит правила выдачи и возврата,
 * использует настройки из {@link ApplicationConfig}.
 */
public class RentalService {

    private static final Logger LOG = LoggerFactory.getLogger(RentalService.class);

    private final RentalRepository rentalRepository;
    private final MetricsConfig metrics;
    private final ApplicationConfig config;

    /**
     * Конструктор с внедрением зависимостей.
     *
     * @param rentalRepository репозиторий аренд
     * @param metrics          конфигурация метрик
     * @param config           настройки приложения
     */
    public RentalService(RentalRepository rentalRepository, MetricsConfig metrics, ApplicationConfig config) {
        this.rentalRepository = rentalRepository;
        this.metrics = metrics;
        this.config = config;
    }

    /**
     * Оформляет аренду велосипеда с учётом статуса, лимита активных аренд
     * и разрешения нескольких аренд на клиента.
     *
     * @param customer клиент
     * @param bicycle  велосипед
     * @return созданная аренда
     * @throws IllegalStateException если аренда невозможна по правилам
     */
    public Rental createRental(Customer customer, Bicycle bicycle) {
        metrics.incrementTotalOperations();
        LOG.info("Zapros na sozdanie arendy: env={}, klient={}, velosiped={}",
                config.getEnvironment(), customer.getName(), bicycle.getModel());

        if (bicycle.getStatus() == BicycleStatus.RENTED) {
            metrics.incrementErrorOperations();
            metrics.incrementBicycleRentalErrors();
            LOG.warn("Otkaz: velosiped {} ushe arendovan", bicycle.getModel());
            throw new IllegalStateException("Velosiped ushe arendovan");
        }
        if (bicycle.getStatus() == BicycleStatus.MAINTENANCE) {
            metrics.incrementErrorOperations();
            metrics.incrementBicycleRentalErrors();
            LOG.warn("Otkaz: velosiped {} nahoditsya na obsluzchyvanii", bicycle.getModel());
            throw new IllegalStateException("Velosiped nahoditsya na obsluchzivanii");
        }

        Optional<Rental> activeRental = rentalRepository.findActiveByBicycle(bicycle);
        if (activeRental.isPresent()) {
            metrics.incrementErrorOperations();
            metrics.incrementBicycleRentalErrors();
            LOG.warn("Otkaz: dlya velosipeda {} ushe est aktivnaya arenda", bicycle.getModel());
            throw new IllegalStateException("Dlya velosipeda ushe suchestvuet aktivnaya arenda");
        }

        long activeCount = rentalRepository.findAll().stream().filter(Rental::isActive).count();
        if (activeCount >= config.getMaxActiveRentals()) {
            metrics.incrementErrorOperations();
            metrics.incrementRentalLimitExceeded();
            LOG.warn("Otkaz: Dostignut limit aktivnyh arend {} (tekuchee: {})",
                    config.getMaxActiveRentals(), activeCount);
            throw new IllegalStateException("Dostignut limit aktivnyh arend: " + config.getMaxActiveRentals());
        }

        if (!config.isAllowMultiplePerCustomer()) {
            long customerActive = rentalRepository.findAll().stream()
                    .filter(r -> r.isActive() && r.getCustomer().equals(customer))
                    .count();
            if (customerActive > 0) {
                metrics.incrementErrorOperations();
                metrics.incrementBicycleRentalErrors();
                LOG.warn("Otkaz: Klient {}  uzhe imeet aktivnuy arendu (zaprecheno v okruchzenii {})",
                        customer.getName(), config.getEnvironment());
                throw new IllegalStateException("Klient ushe imeet activnuyu arendu");
            }
        }

        try {
            int rentalId = rentalRepository.nextId();
            Rental rental = new Rental(rentalId, customer, bicycle, LocalDateTime.now());
            bicycle.setStatus(BicycleStatus.RENTED);
            rentalRepository.save(rental);

            metrics.incrementSuccessfulOperations();
            metrics.incrementBicycleRentals();
            LOG.info("Arenda uspeshno sozdana: id={}, klient={}, velosiped={}",
                    rentalId, customer.getName(), bicycle.getModel());
            return rental;
        } catch (Exception e) {
            metrics.incrementErrorOperations();
            LOG.error("Oshibka pri sohranenii arendy dlya velosipeda {}", bicycle.getModel(), e);
            throw e;
        }
    }

    /**
     * Возвращает велосипед и закрывает активную аренду.
     *
     * @param rental аренда для завершения
     * @throws IllegalStateException если аренда уже завершена
     */
    public void returnBicycle(Rental rental) {
        metrics.incrementTotalOperations();
        LOG.info("Zapros na vozvrat velosipeda: id={}", rental.getId());

        if (!rental.isActive()) {
            metrics.incrementErrorOperations();
            LOG.warn("Otkaz: arenda {} uche zaverchena", rental.getId());
            throw new IllegalStateException("Arenda uzhe zavershena");
        }
        rental.setEndTime(LocalDateTime.now());
        rental.getBicycle().setStatus(BicycleStatus.AVAILABLE);
        rentalRepository.save(rental);

        metrics.incrementSuccessfulOperations();
        LOG.info("Velosiped uspechno vozvrachen: id={}, model={}",
                rental.getId(), rental.getBicycle().getModel());
    }
}