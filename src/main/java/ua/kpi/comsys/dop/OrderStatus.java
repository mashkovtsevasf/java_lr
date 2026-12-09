package ua.kpi.comsys.dop;

// Order lifecycle states. Data only, the logic lives in OrderProcessor.
public sealed interface OrderStatus permits Pending, Paid, Shipped, Cancelled {
}
