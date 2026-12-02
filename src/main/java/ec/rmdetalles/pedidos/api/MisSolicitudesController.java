package ec.rmdetalles.pedidos.api;

import ec.rmdetalles.pedidos.config.NegocioContext;
import ec.rmdetalles.pedidos.repository.PedidoRepository;
import ec.rmdetalles.pedidos.repository.EstadoPedidoRepository;
import ec.rmdetalles.pedidos.repository.PedidoDetalleRepository;
import ec.rmdetalles.pedidos.service.PedidoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/mis-solicitudes")
public class MisSolicitudesController {
    private final ec.rmdetalles.pedidos.service.PaginacionJdbc paginas;
    private final JdbcTemplate jdbc;
    private final PedidoService service;
    private final PedidoRepository pedidos;
    private final EstadoPedidoRepository estados;
    private final PedidoDetalleRepository detalles;
    public MisSolicitudesController(JdbcTemplate jdbc, PedidoService service, PedidoRepository pedidos,
                                    EstadoPedidoRepository estados, PedidoDetalleRepository detalles,
                                    ec.rmdetalles.pedidos.service.PaginacionJdbc paginas) {
        this.paginas=paginas;
        this.jdbc=jdbc; this.service=service; this.pedidos=pedidos; this.estados=estados; this.detalles=detalles;
    }
    private UUID cliente(JwtAuthenticationToken auth) {
        var ids=jdbc.queryForList("""
            SELECT c.id FROM rm_detalles.cliente_cuentas cc
            JOIN rm_detalles.clientes c ON c.id=cc.cliente_id AND c.negocio_id=cc.negocio_id
            WHERE cc.usuario_id=? AND cc.negocio_id=? AND c.activo=TRUE
            """, UUID.class, UUID.fromString(auth.getToken().getSubject()),NegocioContext.getRequired());
        if(ids.isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Completa tu perfil de cliente o contacta con la tienda si está inactivo.");
        return ids.getFirst();
    }
    private MiSolicitudResponse respuesta(ec.rmdetalles.pedidos.domain.Pedido pedido) {
        UUID negocio=NegocioContext.getRequired();
        String nombre=estados.findByNegocioIdAndCodigoAndActivoTrue(negocio,pedido.getEstadoCodigo())
                .map(e->e.getNombre()).orElse(pedido.getEstadoCodigo());
        return new MiSolicitudResponse(pedido.getId(),pedido.getEstadoCodigo(),nombre,pedido.getFechaSolicitada(),pedido.getCreadoEn(),
                detalles.findByNegocioIdAndPedidoIdOrderByIdAsc(negocio,pedido.getId()).stream().map(PedidoDetalleResponse::from).toList());
    }
    @GetMapping @Transactional(readOnly=true)
    public List<MiSolicitudResponse> listar(JwtAuthenticationToken auth) {
        return pedidos.findByNegocio_IdAndCliente_IdOrderByCreadoEnDesc(NegocioContext.getRequired(),cliente(auth)).stream().map(this::respuesta).toList();
    }
    @GetMapping("/pagina") @Transactional(readOnly=true)
    public Pagina<MiSolicitudResponse> pagina(@RequestParam java.util.Map<String,String> consulta,JwtAuthenticationToken auth){
        UUID negocio=NegocioContext.getRequired(),cliente=cliente(auth);
        var f=paginas.filtro("FROM rm_detalles.pedidos p","p.negocio_id=? AND p.cliente_id=?",List.of(negocio,cliente),consulta)
                .texto("p.id::text","p.estado_codigo").fechas("p.creado_en");
        return f.pagina("p.id","p.creado_en DESC,p.id DESC",id->obtener(id,auth),null);
    }
    @GetMapping("/{id}") @Transactional(readOnly=true)
    public MiSolicitudResponse obtener(@PathVariable UUID id, JwtAuthenticationToken auth) {
        return respuesta(pedidos.findByIdAndNegocio_IdAndCliente_Id(id,NegocioContext.getRequired(),cliente(auth))
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"No se encontró tu solicitud.")));
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional
    public MiSolicitudResponse crear(@Valid @RequestBody MiSolicitudRequest request, JwtAuthenticationToken auth) {
        UUID cliente=cliente(auth), negocio=NegocioContext.getRequired();
        for(var item:request.detalles()) {
            if(item.productoId()!=null) {
                Integer total=jdbc.queryForObject("""
                    SELECT count(*) FROM rm_detalles.productos p
                    LEFT JOIN rm_detalles.categorias c ON c.id=p.categoria_id AND c.negocio_id=p.negocio_id
                    WHERE p.id=? AND p.negocio_id=? AND p.activo=TRUE AND p.publicado=TRUE
                      AND (p.categoria_id IS NULL OR c.activa=TRUE)
                    """,Integer.class,item.productoId(),negocio);
                if(total==null || total!=1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Uno de los productos ya no está disponible en el catálogo.");
            }
        }
        var creado=service.crearSolicitudCliente(new SolicitudRequest(cliente,request.fechaSolicitada(),request.detallePersonalizacion(),request.observaciones(),
                request.detalles().stream().map(i->new DetalleSolicitudRequest(i.productoId(),i.descripcion(),i.cantidad(),null)).toList()));
        return new MiSolicitudResponse(creado.id(),creado.estadoCodigo(),creado.estadoNombre(),creado.fechaSolicitada(),creado.creadoEn(),creado.detalles());
    }
}
