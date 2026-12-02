package ec.rmdetalles.pedidos.api;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record MiSolicitudResponse(UUID id, String estadoCodigo, String estadoNombre,
        LocalDate fechaSolicitada, OffsetDateTime creadoEn, List<PedidoDetalleResponse> detalles) { }
