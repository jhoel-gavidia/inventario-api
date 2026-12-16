package com.motorepuestos.inventario.service;

import com.motorepuestos.inventario.producto.dto.ProductoRequest;
import com.motorepuestos.inventario.producto.dto.ProductoUpdateRequest;
import com.motorepuestos.inventario.producto.dto.ProductoResponse;
import com.motorepuestos.inventario.categoria.entity.Categoria;
import com.motorepuestos.inventario.producto.entity.Producto;
import com.motorepuestos.inventario.usuario.entity.Rol;
import com.motorepuestos.inventario.usuario.entity.Usuario;
import com.motorepuestos.inventario.common.exception.ResourceConflictException;
import com.motorepuestos.inventario.common.exception.ResourceNotFoundException;
import com.motorepuestos.inventario.auditoria.repository.AuditoriaRepository;
import com.motorepuestos.inventario.categoria.repository.CategoriaRepository;
import com.motorepuestos.inventario.producto.repository.ProductoRepository;
import com.motorepuestos.inventario.producto.service.ProductoService;
import com.motorepuestos.inventario.usuario.repository.UsuarioRepository;
import com.motorepuestos.inventario.support.AbstractIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductoServiceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private ProductoService productoService;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private AuditoriaRepository auditoriaRepository;

    private Categoria categoria;

    private Producto producto;

    @BeforeEach
    void setUp() {

        categoria = new Categoria();
        categoria.setNombre("Filtros");
        categoria.setEstado(true);
        categoria = categoriaRepository.save(categoria);

        producto = new Producto();
        producto.setCodigo("FIL-001");
        producto.setNombre("Filtro de aceite");
        producto.setCategoria(categoria);
        producto.setPrecioCompra(new BigDecimal("10.00"));
        producto.setPrecioVenta(new BigDecimal("15.00"));
        producto.setStockActual(10);
        producto.setEstado(true);
        producto = productoRepository.save(producto);

        Usuario usuario = new Usuario();
        usuario.setUsername("usuario.test");
        usuario.setPassword("password-test");
        usuario.setRol(Rol.USER);
        usuario.setEstado(true);
        usuarioRepository.save(usuario);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "usuario.test",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                )
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        auditoriaRepository.deleteAll();
        productoRepository.deleteAll();
        categoriaRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void obtenerTodos_conEstadoActivo_noDebeRetornarProductosEliminados() {

        // Arrange
        productoService.eliminar(producto.getId());

        productoService.crear(crearProductoRequest(
                "FIL-002",
                "Filtro de aire",
                categoria.getId(),
                "8.00",
                "12.00",
                10,
                true
        ));

        // Act
        List<ProductoResponse> productos = productoService.obtenerTodos(null, true, null, null);

        // Assert
        assertThat(productos).hasSize(1);
        assertThat(productos.get(0).getCodigo()).isEqualTo("FIL-002");
    }

    @Test
    void obtenerPorId_productoEliminado_debeLanzarExcepcion() {

        // Arrange
        productoService.eliminar(producto.getId());

        // Act & Assert
        assertThatThrownBy(() -> productoService.obtenerPorId(producto.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void crear_conCategoriaInactiva_debeLanzarExcepcion() {

        // Arrange
        categoria.setEstado(false);
        categoriaRepository.save(categoria);

        ProductoRequest request = crearProductoRequest(
                "FIL-002",
                "Filtro de aire",
                categoria.getId(),
                "8.00",
                "12.00",
                10,
                true
        );

        // Act & Assert
        assertThatThrownBy(() -> productoService.crear(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void actualizar_conCategoriaInactiva_debeLanzarExcepcion() {

        // Arrange
        categoria.setEstado(false);
        categoriaRepository.save(categoria);

        ProductoUpdateRequest request = crearProductoUpdateRequest(
                "FIL-001",
                "Filtro de aceite",
                categoria.getId(),
                "10.00",
                "15.00",
                true
        );

        // Act & Assert
        assertThatThrownBy(() -> productoService.actualizar(producto.getId(), request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void crear_conCodigoDeProductoEliminado_debePermitirReutilizarlo() {

        // Arrange
        productoService.eliminar(producto.getId());

        // Act
        ProductoResponse reutilizado = productoService.crear(crearProductoRequest(
                "FIL-001",
                "Filtro de aceite nuevo",
                categoria.getId(),
                "10.00",
                "15.00",
                10,
                true
        ));

        // Assert
        assertThat(reutilizado.getCodigo()).isEqualTo("FIL-001");
    }

    @Test
    void eliminar_dosVeces_noDebeDuplicarAuditoria() {

        // Arrange
        Long productoId = producto.getId();

        productoService.eliminar(productoId);

        // Act
        assertThatThrownBy(() -> productoService.eliminar(productoId))
                .isInstanceOf(ResourceNotFoundException.class);

        // Assert
        assertThat(auditoriaRepository
                .findByEntidadAndEntidadIdOrderByFechaDesc("PRODUCTO", productoId, org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                .hasSize(1);
    }

    @Test
    void crear_debeGuardarProducto() {

        // Arrange
        ProductoRequest request = crearProductoRequest(
                "FIL-002",
                "Filtro de aire",
                categoria.getId(),
                "8.00",
                "12.00",
                10,
                true
        );

        // Act
        ProductoResponse response = productoService.crear(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId()).isNotNull();
        assertThat(response.getCodigo()).isEqualTo("FIL-002");
        assertThat(response.getNombre()).isEqualTo("Filtro de aire");
        assertThat(response.getStockActual()).isEqualTo(10);

        Producto productoGuardado = productoRepository
                .findById(response.getId())
                .orElseThrow();

        assertThat(productoGuardado.getCodigo())
                .isEqualTo("FIL-002");

        assertThat(productoGuardado.getNombre())
                .isEqualTo("Filtro de aire");

        assertThat(productoGuardado.getCategoria().getId())
                .isEqualTo(categoria.getId());

        assertThat(productoGuardado.getPrecioCompra())
                .isEqualByComparingTo("8.00");

        assertThat(productoGuardado.getPrecioVenta())
                .isEqualByComparingTo("12.00");

        assertThat(productoGuardado.getStockActual())
                .isEqualTo(10);

        assertThat(productoGuardado.getEstado())
                .isTrue();
    }

    @Test
    void crear_conCodigoDuplicado_debeLanzarExcepcion() {

        // Arrange
        ProductoRequest request = crearProductoRequest(
                "FIL-001",
                "Otro filtro",
                categoria.getId(),
                "7.00",
                "11.00",
                0,
                true
        );

        // Act & Assert
        assertThatThrownBy(() -> productoService.crear(request))
                .isInstanceOf(ResourceConflictException.class);

        assertThat(productoRepository.findAll())
                .hasSize(1);
    }

    @Test
    void crear_conCategoriaInexistente_debeLanzarExcepcion() {

        // Arrange
        ProductoRequest request = crearProductoRequest(
                "FIL-002",
                "Filtro de aire",
                999999L,
                "8.00",
                "12.00",
                0,
                true
        );

        // Act & Assert
        assertThatThrownBy(() -> productoService.crear(request))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(productoRepository.findAll())
                .hasSize(1);
    }

    @Test
    void obtenerPorId_debeRetornarProducto() {

        // Act
        ProductoResponse response =
                productoService.obtenerPorId(producto.getId());

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId())
                .isEqualTo(producto.getId());

        assertThat(response.getCodigo())
                .isEqualTo("FIL-001");

        assertThat(response.getNombre())
                .isEqualTo("Filtro de aceite");
    }

    @Test
    void obtenerPorId_productoInexistente_debeLanzarExcepcion() {

        assertThatThrownBy(
                () -> productoService.obtenerPorId(999999L)
        )
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void obtenerTodos_debeRetornarProductos() {

        // Arrange
        Producto segundoProducto = new Producto();
        segundoProducto.setCodigo("FIL-002");
        segundoProducto.setNombre("Filtro de aire");
        segundoProducto.setCategoria(categoria);
        segundoProducto.setPrecioCompra(new BigDecimal("8.00"));
        segundoProducto.setPrecioVenta(new BigDecimal("12.00"));
        segundoProducto.setStockActual(20);
        segundoProducto.setEstado(true);

        productoRepository.save(segundoProducto);

        // Act
        List<ProductoResponse> responses =
                productoService.obtenerTodos(null, null, null, null);

        // Assert
        assertThat(responses)
                .hasSize(2);

        assertThat(responses)
                .extracting(ProductoResponse::getCodigo)
                .containsExactlyInAnyOrder(
                        "FIL-001",
                        "FIL-002"
                );
    }

    @Test
    void actualizar_debeActualizarProducto() {

        // Arrange
        ProductoUpdateRequest request = crearProductoUpdateRequest(
                "FIL-010",
                "Filtro de aceite premium",
                categoria.getId(),
                "13.00",
                "20.00",
                true
        );

        // Act
        ProductoResponse response =
                productoService.actualizar(producto.getId(), request);

        // Assert
        assertThat(response.getId())
                .isEqualTo(producto.getId());

        assertThat(response.getCodigo())
                .isEqualTo("FIL-010");

        assertThat(response.getNombre())
                .isEqualTo("Filtro de aceite premium");

        assertThat(response.getPrecioCompra())
                .isEqualByComparingTo("13.00");

        assertThat(response.getPrecioVenta())
                .isEqualByComparingTo("20.00");

        Producto productoActualizado =
                productoRepository.findById(producto.getId())
                        .orElseThrow();

        assertThat(productoActualizado.getCodigo())
                .isEqualTo("FIL-010");

        assertThat(productoActualizado.getNombre())
                .isEqualTo("Filtro de aceite premium");

        assertThat(productoActualizado.getPrecioCompra())
                .isEqualByComparingTo("13.00");

        assertThat(productoActualizado.getPrecioVenta())
                .isEqualByComparingTo("20.00");
    }

    @Test
    void actualizar_conMismoCodigo_debeActualizarProducto() {

        // Arrange
        ProductoUpdateRequest request = crearProductoUpdateRequest(
                "FIL-001",
                "Filtro actualizado",
                categoria.getId(),
                "11.00",
                "17.00",
                true
        );

        // Act
        ProductoResponse response =
                productoService.actualizar(producto.getId(), request);

        // Assert
        assertThat(response.getCodigo())
                .isEqualTo("FIL-001");

        assertThat(response.getNombre())
                .isEqualTo("Filtro actualizado");

        assertThat(response.getPrecioCompra())
                .isEqualByComparingTo("11.00");

        assertThat(response.getPrecioVenta())
                .isEqualByComparingTo("17.00");
    }

    @Test
    void actualizar_conCodigoDuplicado_debeLanzarExcepcion() {

        // Arrange
        Producto segundoProducto = new Producto();
        segundoProducto.setCodigo("FIL-002");
        segundoProducto.setNombre("Filtro de aire");
        segundoProducto.setCategoria(categoria);
        segundoProducto.setPrecioCompra(new BigDecimal("8.00"));
        segundoProducto.setPrecioVenta(new BigDecimal("12.00"));
        segundoProducto.setStockActual(20);
        segundoProducto.setEstado(true);

        productoRepository.save(segundoProducto);

        ProductoUpdateRequest request = crearProductoUpdateRequest(
                "FIL-002",
                "Filtro actualizado",
                categoria.getId(),
                "11.00",
                "17.00",
                true
        );

        // Act & Assert
        assertThatThrownBy(
                () -> productoService.actualizar(producto.getId(), request)
        )
                .isInstanceOf(ResourceConflictException.class);

        Producto productoSinCambios =
                productoRepository.findById(producto.getId())
                        .orElseThrow();

        assertThat(productoSinCambios.getCodigo())
                .isEqualTo("FIL-001");
    }

    @Test
    void actualizar_conCategoriaInexistente_debeLanzarExcepcion() {

        // Arrange
        ProductoUpdateRequest request = crearProductoUpdateRequest(
                "FIL-010",
                "Filtro actualizado",
                999999L,
                "11.00",
                "17.00",
                true
        );

        // Act & Assert
        assertThatThrownBy(
                () -> productoService.actualizar(producto.getId(), request)
        )
                .isInstanceOf(ResourceNotFoundException.class);

        Producto productoSinCambios =
                productoRepository.findById(producto.getId())
                        .orElseThrow();

        assertThat(productoSinCambios.getCodigo())
                .isEqualTo("FIL-001");
    }

    @Test
    void actualizar_productoInexistente_debeLanzarExcepcion() {

        // Arrange
        ProductoUpdateRequest request = crearProductoUpdateRequest(
                "FIL-010",
                "Filtro actualizado",
                categoria.getId(),
                "11.00",
                "17.00",
                true
        );

        // Act & Assert
        assertThatThrownBy(
                () -> productoService.actualizar(999999L, request)
        )
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void eliminar_debeRealizarSoftDelete() {

        // Act
        productoService.eliminar(producto.getId());

        // Assert
        Producto productoActualizado =
                productoRepository.findById(producto.getId())
                        .orElseThrow();

        assertThat(productoActualizado.getEstado())
                .isFalse();

        // El registro sigue existiendo porque es soft delete
        assertThat(productoRepository.existsById(producto.getId()))
                .isTrue();
    }

    @Test
    void eliminar_productoInexistente_debeLanzarExcepcion() {

        assertThatThrownBy(
                () -> productoService.eliminar(999999L)
        )
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private ProductoRequest crearProductoRequest(
            String codigo,
            String nombre,
            Long categoriaId,
            String precioCompra,
            String precioVenta,
            Integer stockInicial,
            Boolean estado
    ) {
        ProductoRequest request = new ProductoRequest();

        request.setCodigo(codigo);
        request.setNombre(nombre);
        request.setCategoriaId(categoriaId);
        request.setPrecioCompra(new BigDecimal(precioCompra));
        request.setPrecioVenta(new BigDecimal(precioVenta));
        request.setStockInicial(stockInicial);
        request.setEstado(estado);

        return request;
    }

    private ProductoUpdateRequest crearProductoUpdateRequest(
            String codigo,
            String nombre,
            Long categoriaId,
            String precioCompra,
            String precioVenta,
            Boolean estado
    ) {
        ProductoUpdateRequest request = new ProductoUpdateRequest();

        request.setCodigo(codigo);
        request.setNombre(nombre);
        request.setCategoriaId(categoriaId);
        request.setPrecioCompra(new BigDecimal(precioCompra));
        request.setPrecioVenta(new BigDecimal(precioVenta));
        request.setEstado(estado);

        return request;
    }
}