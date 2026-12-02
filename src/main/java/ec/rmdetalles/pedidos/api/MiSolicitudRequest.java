package ec.rmdetalles.pedidos.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record MiSolicitudRequest(@FutureOrPresent LocalDate fechaSolicitada,
        @Size(max=10000) String detallePersonalizacion, @Size(max=10000) String observaciones,
        @NotEmpty @Size(max=30) List<@NotNull @Valid Item> detalles) {
    public record Item(UUID productoId, @Size(max=300) String descripcion,
                       @Min(1) @Max(99) int cantidad) { }
}
