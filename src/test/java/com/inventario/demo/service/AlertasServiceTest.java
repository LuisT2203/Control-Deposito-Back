package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.inventario.demo.Dto.AlertasDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.UnidadMedida;

@ExtendWith(MockitoExtension.class)
class AlertasServiceTest {

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private SaldoService saldoService;

	private AlertasService service;

	@BeforeEach
	void setUp() {
		service = new AlertasService(productoRepository, loteRepository, saldoService);
	}

	@Test
	void avisaCuandoElSaldoIgualaElMinimo_rn07() {
		Producto papel = producto(1, "Papel higiénico", "20");
		cuandoProductos(papel);
		when(saldoService.saldos()).thenReturn(Map.of(1, new BigDecimal("20")));

		AlertasDTO alertas = service.alertas();

		assertEquals(1, alertas.getStockBajo().size());
		assertEquals(new BigDecimal("0"), alertas.getStockBajo().get(0).getFaltante());
	}

	@Test
	void avisaCuandoElSaldoEstaPorDebajoYCalculaElFaltante() {
		Producto papel = producto(1, "Papel higiénico", "20");
		cuandoProductos(papel);
		when(saldoService.saldos()).thenReturn(Map.of(1, new BigDecimal("5")));

		AlertasDTO alertas = service.alertas();

		assertEquals(1, alertas.getStockBajo().size());
		assertEquals(new BigDecimal("15"), alertas.getStockBajo().get(0).getFaltante());
	}

	@Test
	void unProductoPorEncimaDelMinimoNoAvisa() {
		Producto papel = producto(1, "Papel higiénico", "20");
		cuandoProductos(papel);
		when(saldoService.saldos()).thenReturn(Map.of(1, new BigDecimal("25")));

		AlertasDTO alertas = service.alertas();

		assertTrue(alertas.getStockBajo().isEmpty());
	}

	@Test
	void elMinimoCeroSignificaSinControlYNoAvisa_d47() {
		Producto escoba = producto(2, "Escobas", "0");
		cuandoProductos(escoba);
		when(saldoService.saldos()).thenReturn(Map.of(2, BigDecimal.ZERO));

		AlertasDTO alertas = service.alertas();

		assertTrue(alertas.getStockBajo().isEmpty());
	}

	@Test
	void avisaALosSesentaDiasExactos_rn16() {
		Producto jabon = producto(3, "Jabón líquido", "2");
		Lote lote = lote(10, jabon, LocalDate.now().plusDays(60));
		cuandoLotes(lote);
		when(saldoService.saldosPorLote()).thenReturn(Map.of(10, new BigDecimal("3")));

		AlertasDTO alertas = service.alertas();

		assertEquals(1, alertas.getPorVencer().size());
		assertEquals(60, alertas.getPorVencer().get(0).getDias());
		assertTrue(alertas.getVencidos().isEmpty());
	}

	@Test
	void noAvisaALosSesentaYUno() {
		Producto jabon = producto(3, "Jabón líquido", "2");
		Lote lote = lote(10, jabon, LocalDate.now().plusDays(61));
		cuandoLotes(lote);
		when(saldoService.saldosPorLote()).thenReturn(Map.of(10, new BigDecimal("3")));

		AlertasDTO alertas = service.alertas();

		assertTrue(alertas.getPorVencer().isEmpty());
		assertTrue(alertas.getVencidos().isEmpty());
	}

	@Test
	void elVencidoApareceConSusDiasYElAgotadoNo_rn17() {
		Producto jabon = producto(3, "Jabón líquido", "2");
		Lote conSaldo = lote(10, jabon, LocalDate.now().minusDays(4));
		Lote agotado = lote(11, jabon, LocalDate.now().minusDays(2));
		cuandoLotes(conSaldo, agotado);
		when(saldoService.saldosPorLote()).thenReturn(Map.of(10, new BigDecimal("2"), 11, BigDecimal.ZERO));

		AlertasDTO alertas = service.alertas();

		assertEquals(1, alertas.getVencidos().size());
		assertEquals(10, alertas.getVencidos().get(0).getIdLote());
		assertEquals(-4, alertas.getVencidos().get(0).getDias());
		assertTrue(alertas.getPorVencer().isEmpty());
	}

	@Test
	void unLoteQueVenceHoyCuentaComoPorVencer() {
		Producto jabon = producto(3, "Jabón líquido", "2");
		Lote lote = lote(10, jabon, LocalDate.now());
		cuandoLotes(lote);
		when(saldoService.saldosPorLote()).thenReturn(Map.of(10, new BigDecimal("1")));

		AlertasDTO alertas = service.alertas();

		assertEquals(1, alertas.getPorVencer().size());
		assertEquals(0, alertas.getPorVencer().get(0).getDias());
	}

	private void cuandoProductos(Producto... productos) {
		when(productoRepository.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(productos));
	}

	private void cuandoLotes(Lote... lotes) {
		when(loteRepository.findByFechaVencimientoIsNotNullOrderByFechaVencimientoAscIdLoteAsc())
				.thenReturn(List.of(lotes));
	}

	private Producto producto(int id, String nombre, String minimo) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setUnidad(UnidadMedida.UND);
		producto.setStockMinimo(new BigDecimal(minimo));
		producto.setActivo(true);
		return producto;
	}

	private Lote lote(int id, Producto producto, LocalDate vence) {
		Lote lote = new Lote();
		lote.setIdLote(id);
		lote.setProducto(producto);
		lote.setFechaVencimiento(vence);
		lote.setCostoUnitario(new BigDecimal("100"));
		lote.setCantidadInicial(BigDecimal.TEN);
		return lote;
	}
}
