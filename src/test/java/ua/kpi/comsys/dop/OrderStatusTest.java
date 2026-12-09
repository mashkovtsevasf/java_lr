package ua.kpi.comsys.dop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class OrderStatusTest {

    @Test
    void paidRejectsNullPaymentId() {
        assertThrows(IllegalArgumentException.class, () -> new Paid(null, BigDecimal.ONE));
    }

    @Test
    void paidRejectsBlankPaymentId() {
        assertThrows(IllegalArgumentException.class, () -> new Paid("  ", BigDecimal.ONE));
    }

    @Test
    void paidRejectsNullAmount() {
        assertThrows(IllegalArgumentException.class, () -> new Paid("PAY-1", null));
    }

    @Test
    void paidRejectsZeroAmount() {
        assertThrows(IllegalArgumentException.class, () -> new Paid("PAY-1", BigDecimal.ZERO));
    }

    @Test
    void paidRejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class, () -> new Paid("PAY-1", new BigDecimal("-1")));
    }

    @Test
    void shippedRejectsNullTrackingCode() {
        assertThrows(IllegalArgumentException.class, () -> new Shipped(null, LocalDate.now()));
    }

    @Test
    void shippedRejectsBlankTrackingCode() {
        assertThrows(IllegalArgumentException.class, () -> new Shipped("", LocalDate.now()));
    }

    @Test
    void shippedRejectsNullDate() {
        assertThrows(IllegalArgumentException.class, () -> new Shipped("TRK-7", null));
    }

    @Test
    void cancelledRejectsNullReason() {
        assertThrows(IllegalArgumentException.class, () -> new Cancelled(null));
    }

    @Test
    void cancelledRejectsBlankReason() {
        assertThrows(IllegalArgumentException.class, () -> new Cancelled(" "));
    }

    @Test
    void recordsAreValueBased() {
        assertEquals(new Cancelled("x"), new Cancelled("x"));
        assertEquals(new Pending(), new Pending());
    }
}
