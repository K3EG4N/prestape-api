# Ciclo de vida del préstamo

Estados de `loans.status` y transiciones implementadas en `LoanService`.

```mermaid
stateDiagram-v2
    [*] --> PENDING_PICKUP: Reservar (solicitante o gestión)
    PENDING_PICKUP --> ACTIVE: Registrar entrega (gestión)<br/>dentro del plazo, sin equipos dañados
    PENDING_PICKUP --> CANCELLED: Cancelar (solicitante o gestión)
    PENDING_PICKUP --> CANCELLED: Plazo de recojo vencido<br/>(tarea cada 5 min)
    ACTIVE --> RETURNED: Registrar devolución (gestión)<br/>tardía si excede la tolerancia
    RETURNED --> [*]
    CANCELLED --> [*]
```

| Transición | Efecto en los equipos |
|---|---|
| Reservar | Pasan de `AVAILABLE` a `LOANED` |
| Registrar entrega | Se guarda la condición de entrega de cada equipo |
| Registrar devolución | Se guarda la condición de devolución; vuelven a `AVAILABLE` o, si están dañados, a `IN_MAINTENANCE` |
| Cancelar | Vuelven a `AVAILABLE` |
