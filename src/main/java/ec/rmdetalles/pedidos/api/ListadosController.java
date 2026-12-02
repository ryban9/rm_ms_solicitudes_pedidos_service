package ec.rmdetalles.pedidos.api;
import ec.rmdetalles.pedidos.config.NegocioContext;
import ec.rmdetalles.pedidos.service.PaginacionJdbc;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import ec.rmdetalles.pedidos.service.PedidoService;
import ec.rmdetalles.pedidos.repository.EstadoPedidoRepository;
@RestController
@Transactional(readOnly=true)
public class ListadosController {
private final PaginacionJdbc paginas;private final PedidoService pedidos;private final EstadoPedidoRepository estados;
public ListadosController(PaginacionJdbc paginas,PedidoService pedidos,EstadoPedidoRepository estados){this.paginas=paginas;this.pedidos=pedidos;this.estados=estados;}

@GetMapping("/api/v1/solicitudes/pagina")
public Pagina<PedidoResponse> solicitudes(@RequestParam Map<String,String> consulta){return buscar(consulta,true);}
@GetMapping("/api/v1/pedidos/pagina")
public Pagina<PedidoResponse> pedidos(@RequestParam Map<String,String> consulta){return buscar(consulta,false);}
private Pagina<PedidoResponse> buscar(Map<String,String> consulta,boolean solicitudes){
 UUID n=NegocioContext.getRequired();var iniciales=estados.findByNegocioIdAndActivoTrueAndInicialTrue(n);
 if(iniciales.size()!=1)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Revisa el estado inicial del negocio.");
 var f=paginas.filtro("FROM rm_detalles.pedidos p JOIN rm_detalles.clientes c ON c.id=p.cliente_id AND c.negocio_id=p.negocio_id LEFT JOIN rm_detalles.estados_pedido e ON e.codigo=p.estado_codigo AND e.negocio_id=p.negocio_id","p.negocio_id=?",List.of(n),consulta)
 .condicion("p.estado_codigo"+(solicitudes?"=":"<>")+"?",iniciales.getFirst().getCodigo())
 .texto("p.id::text","c.nombres","p.observaciones").fechas("p.creado_en");
 if(!f.valor("estado").isEmpty()&&!f.valor("estado").equals("todos"))f.condicion("(p.estado_codigo=? OR e.nombre=?)",f.valor("estado"),f.valor("estado"));
 if(f.valor("sinVenta").equals("true"))f.condicion("NOT EXISTS(SELECT 1 FROM rm_detalles.ventas v WHERE v.pedido_id=p.id AND v.negocio_id=p.negocio_id AND v.anulada=FALSE)");
 return f.pagina("p.id","p.creado_en DESC,p.id DESC",pedidos::resumen,null);
}
}
