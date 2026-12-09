package ua.kpi.comsys.dop;

// Text blocks keep the trailing newline after the last line.
public class OrderProcessor {

    public String process(OrderStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Status cannot be null");
        }
        // sealed hierarchy, so the switch is exhaustive and needs no default
        return switch (status) {
            case Pending _ -> """
                    Order Status: PENDING
                    Details: Order is currently pending processing.
                    """;
            case Paid p -> """
                    Order Status: PAID
                    Details: Payment ID: %s, Amount: $%s
                    """.formatted(p.paymentID(), p.amount());
            case Shipped s -> """
                    Order Status: SHIPPED
                    Details: Tracking Code: %s, Dispatch Date: %s
                    """.formatted(s.trackingCode(), s.dispatchDate());
            case Cancelled c -> """
                    Order Status: CANCELLED
                    Details: Reason: %s
                    """.formatted(c.reason());
        };
    }
}
