package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.inventario.demo.Dto.LoteDisponibleDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.UnidadMedida;
import com.inventario.demo.utils.ModeloNotFoundException;

@ExtendWith(MockitoExtension.class)
class LoteServiceTest {

	@Mock
	private LoteRepository loteRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private SaldoService saldoService;

	@Test
	void disponiblesOrdenaPorVencimientoYDescartaLosSinSaldo_rn23() {
		Producto jabon = producto(3, "Jabón líquido");
		Lote primero = lote(1, jabon, LocalDate.of(2027, 6, 30));
		Lote segundo = lote(2, jabon, LocalDate.of(2026, 12, 31));
		Lote agotado = lote(3, jabon, null);
		Lote vencido = lote(4, jabon, LocalDate.now().minusDays(1));
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		when(loteRepository.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(3))
				.thenReturn(List.of(primero, segundo, agotado, vencido));
		when(saldoService.saldosPorLote(3)).thenReturn(Map.of(
				1, new BigDecimal("10"),
				2, new BigDecimal("4"),
				3, BigDecimal.ZERO,
				4, new BigDecimal("2")));

		List<LoteDisponibleDTO> lotes = new LoteService(loteRepository, productoRepository, saldoService)
				.lotesConSaldo(3);

		assertEquals(List.of(4, 2, 1), lotes.stream().map(LoteDisponibleDTO::getIdLote).toList());
		assertTrue(lotes.get(0).isVencido());
		assertFalse(lotes.get(1).isVencido());
		assertEquals(new BigDecimal("4"), lotes.get(1).getSaldo());
		assertEquals("Jabón líquido", lotes.get(0).getProducto());
	}

	@Test
	void lotesConSaldoDeUnProductoInexistenteDaNoEncontrado() {
		when(productoRepository.findById(99)).thenReturn(Optional.empty());

		assertThrows(ModeloNotFoundException.class,
				() -> new LoteService(loteRepository, productoRepository, saldoService).lotesConSaldo(99));
	}

	@Test
	void elAjustePuedeVerTambienLosLotesAgotados() {
		Producto jabon = producto(3, "Jabón líquido");
		Lote agotado = lote(3, jabon, null);
		when(productoRepository.findById(3)).thenReturn(Optional.of(jabon));
		when(loteRepository.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(3))
				.thenReturn(List.of(agotado));
		when(saldoService.saldosPorLote(3)).thenReturn(Map.of(3, BigDecimal.ZERO));

		var service = new LoteService(loteRepository, productoRepository, saldoService);

		assertTrue(service.lotesConSaldo(3).isEmpty());
		assertEquals(1, service.lotesConSaldo(3, true).size());
	}

	private Producto producto(int id, String nombre) {
		Producto producto = new Producto();
		producto.setIdProducto(id);
		producto.setNombre(nombre);
		producto.setUnidad(UnidadMedida.LT);
		producto.setActivo(true);
		return producto;
	}

	private Lote lote(int id, Producto producto, LocalDate vence) {
		Lote lote = new Lote();
		lote.setIdLote(id);
		lote.setProducto(producto);
		lote.setCostoUnitario(new BigDecimal("800"));
		lote.setFechaVencimiento(vence);
		lote.setCantidadInicial(BigDecimal.TEN);
		return lote;
	}
}
