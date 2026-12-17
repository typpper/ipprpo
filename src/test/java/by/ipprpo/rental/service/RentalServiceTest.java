package by.ipprpo.rental.service;

import by.ipprpo.rental.config.ApplicationConfig;
import by.ipprpo.rental.metrics.MetricsConfig;
import by.ipprpo.rental.model.Bicycle;
import by.ipprpo.rental.model.BicycleStatus;
import by.ipprpo.rental.model.Customer;
import by.ipprpo.rental.model.Rental;
import by.ipprpo.rental.repository.InMemoryRentalRepository;
import by.ipprpo.rental.repository.RentalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RentalServiceTest {

    private RentalRepository repository;
    private RentalService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryRentalRepository();
        ApplicationConfig config = new ApplicationConfig("dev", 5, true, 8085, null);
        service = new RentalService(repository, new MetricsConfig(), config);
    }

    @Test
    void testCreateRentalSuccess() {
        Customer customer = new Customer(1, "Иван");
        Bicycle bicycle = new Bicycle(101, "Stels", BicycleStatus.AVAILABLE);
        Rental rental = service.createRental(customer, bicycle);
        assertNotNull(rental);
        assertEquals(BicycleStatus.RENTED, bicycle.getStatus());
    }

    @Test
    void testCreateRentalAlreadyRented() {
        Customer c1 = new Customer(1, "Иван");
        Bicycle b = new Bicycle(101, "Stels", BicycleStatus.AVAILABLE);
        service.createRental(c1, b);
        Customer c2 = new Customer(2, "Петр");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.createRental(c2, b));
        assertEquals("Velosiped ushe arendovan", e.getMessage());
    }

    @Test
    void testCreateRentalOnMaintenance() {
        Customer customer = new Customer(1, "Иван");
        Bicycle bicycle = new Bicycle(102, "Trek", BicycleStatus.MAINTENANCE);
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.createRental(customer, bicycle));
        assertEquals("Velosiped nahoditsya na obsluchzivanii", e.getMessage());
    }

    @Test
    void testReturnBicycleSuccess() {
        Customer customer = new Customer(1, "Иван");
        Bicycle bicycle = new Bicycle(101, "Stels", BicycleStatus.AVAILABLE);
        Rental rental = service.createRental(customer, bicycle);
        service.returnBicycle(rental);
        assertFalse(rental.isActive());
        assertEquals(BicycleStatus.AVAILABLE, bicycle.getStatus());
    }

    @Test
    void testReturnBicycleAlreadyReturned() {
        Customer customer = new Customer(1, "Иван");
        Bicycle bicycle = new Bicycle(101, "Stels", BicycleStatus.AVAILABLE);
        Rental rental = service.createRental(customer, bicycle);
        service.returnBicycle(rental);
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.returnBicycle(rental));
        assertEquals("Arenda uzhe zavershena", e.getMessage());
    }

    @Test
    void testMaxActiveLimitExceededInTestConfig() {
        ApplicationConfig testConfig = new ApplicationConfig("test", 2, true, 8086, "secret");
        RentalService testService = new RentalService(repository, new MetricsConfig(), testConfig);
        Customer c1 = new Customer(1, "Klient 1");
        testService.createRental(c1, new Bicycle(201, "B1", BicycleStatus.AVAILABLE));
        testService.createRental(c1, new Bicycle(202, "B2", BicycleStatus.AVAILABLE));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> testService.createRental(c1, new Bicycle(203, "B3", BicycleStatus.AVAILABLE)));
        assertEquals("Dostignut limit aktivnyh arend: 2", e.getMessage());
    }

    @Test
    void testMultipleRentalsPerCustomerDisallowedInTestConfig() {
        ApplicationConfig testConfig = new ApplicationConfig("test", 5, false, 8086, "secret");
        RentalService testService = new RentalService(repository, new MetricsConfig(), testConfig);
        Customer c1 = new Customer(1, "Klient 1");
        testService.createRental(c1, new Bicycle(301, "B1", BicycleStatus.AVAILABLE));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> testService.createRental(c1, new Bicycle(302, "B2", BicycleStatus.MAINTENANCE)));
        assertEquals("Klient uzhe imeet aktivnuy arendu", e.getMessage());
    }
}