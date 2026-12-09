package ua.kpi.comsys.dop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class OrderProcessorTest {

    private final OrderProcessor processor = new OrderProcessor();

    @Test
    void pending() {
        assertEquals("""
                Order Status: PENDING
                Details: Order is currently pending processing.
                """, processor.process(new Pending()));
    }

    @Test
    void paid() {
        assertEquals("""
                Order Status: PAID
                Details: Payment ID: PAY-1, Amount: $99.50
                """, processor.process(new Paid("PAY-1", new BigDecimal("99.50"))));
    }

    @Test
    void shipped() {
        assertEquals("""
                Order Status: SHIPPED
                Details: Tracking Code: TRK-7, Dispatch Date: 2026-03-15
                """, processor.process(new Shipped("TRK-7", LocalDate.of(2026, 3, 15))));
    }

    @Test
    void cancelled() {
        assertEquals("""
                Order Status: CANCELLED
                Details: Reason: Out of stock
                """, processor.process(new Cancelled("Out of stock")));
    }

    // process(null) must fail with the exact message from the spec
    @Test
    void nullStatus() {
        var ex = assertThrows(IllegalArgumentException.class, () -> processor.process(null));
        assertEquals("Status cannot be null", ex.getMessage());
    }
}
