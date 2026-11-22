package com.inventario.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.inventario.demo.Dto.MovimientoDTO;
import com.inventario.demo.interfaces.MovimientoRepository;
import com.inventario.demo.modelo.Movimiento;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.modelo.TipoMovimiento;
import com.inventario.demo.modelo.UnidadMedida;

@ExtendWith(MockitoExtension.class)
class MovimientoServiceTest {

	@Mock
	private MovimientoRepository movimientoRepository;

	@Test
	void losUltimosMovimientosTraenProductoYSigno() {
		Producto papel = new Producto();
		papel.setIdProducto(1);
		papel.setNombre("Papel higiénico");
		papel.setUnidad(UnidadMedida.UND);
		Movimiento movimiento = new Movimiento();
		movimiento.setIdMovimiento(7);
		movimiento.setFecha(LocalDate.of(2026, 11, 20));
		movimiento.setTipo(TipoMovimiento.ENTREGA);
		movimiento.setCantidad(new BigDecimal("2"));
		movimiento.setProducto(papel);
		when(movimientoRepository.findAll(any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(movimiento)));

		List<MovimientoDTO> ultimos = new MovimientoService(movimientoRepository).ultimos(5);

		assertEquals(1, ultimos.size());
		assertEquals("Papel higiénico", ultimos.get(0).getProducto());
		assertEquals(0, new BigDecimal("-2").compareTo(ultimos.get(0).getEfecto()));
		ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
		verify(movimientoRepository).findAll(pagina.capture());
		assertEquals(5, pagina.getValue().getPageSize());
	}

	@Test
	void elLimiteSeAjustaEntreUnoYVeinte() {
		when(movimientoRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
		MovimientoService service = new MovimientoService(movimientoRepository);

		service.ultimos(0);
		service.ultimos(100);

		ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
		verify(movimientoRepository, org.mockito.Mockito.times(2)).findAll(pagina.capture());
		assertEquals(1, pagina.getAllValues().get(0).getPageSize());
		assertEquals(20, pagina.getAllValues().get(1).getPageSize());
	}
}
