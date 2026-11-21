package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.LoteDisponibleDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.ILoteService;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.LoteConSaldo;
import com.inventario.demo.modelo.Producto;
import com.inventario.demo.utils.ModeloNotFoundException;

/**
 * Lotes con saldo. El orden es siempre el mismo: el que vence primero, y entre
 * los que no tienen vencimiento, el más viejo. Así la sugerencia de la entrega
 * y la lista de la pantalla no se contradicen (RN23).
 */
@Service
public class LoteService implements ILoteService {

	private static final Comparator<LoteConSaldo> POR_VENCIMIENTO = Comparator
			.comparing((LoteConSaldo lote) -> lote.lote().getFechaVencimiento(),
					Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(lote -> lote.lote().getIdLote());

	private final LoteRepository loteRepository;
	private final ProductoRepository productoRepository;
	private final SaldoService saldoService;

	public LoteService(LoteRepository loteRepository, ProductoRepository productoRepository,
			SaldoService saldoService) {
		this.loteRepository = loteRepository;
		this.productoRepository = productoRepository;
		this.saldoService = saldoService;
	}

	@Override
	@Transactional(readOnly = true)
	public List<LoteDisponibleDTO> lotesConSaldo(Integer idProducto) {
		return lotesConSaldo(idProducto, false);
	}

	@Override
	@Transactional(readOnly = true)
	public List<LoteDisponibleDTO> lotesConSaldo(Integer idProducto, boolean incluirSinSaldo) {
		Producto producto = productoRepository.findById(idProducto)
				.orElseThrow(() -> new ModeloNotFoundException("Producto no encontrado"));
		LocalDate hoy = LocalDate.now();
		Map<Integer, BigDecimal> saldos = saldoService.saldosPorLote(idProducto);
		return loteRepository.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(idProducto)
				.stream()
				.map(lote -> new LoteConSaldo(lote, saldos.getOrDefault(lote.getIdLote(), BigDecimal.ZERO)))
				.filter(candidato -> incluirSinSaldo || candidato.saldo().compareTo(BigDecimal.ZERO) > 0)
				.sorted(POR_VENCIMIENTO)
				.map(candidato -> aDto(candidato, producto, hoy))
				.toList();
	}

	@Override
	public List<LoteConSaldo> disponibles(Producto producto) {
		if (producto == null || producto.getIdProducto() == null) {
			return List.of();
		}
		Map<Integer, BigDecimal> saldos = saldoService.saldosPorLote(producto.getIdProducto());
		return loteRepository
				.findByProductoIdProductoOrderByFechaVencimientoAscIdLoteAsc(producto.getIdProducto())
				.stream()
				.map(lote -> new LoteConSaldo(lote, saldos.getOrDefault(lote.getIdLote(), BigDecimal.ZERO)))
				.filter(candidato -> candidato.saldo().compareTo(BigDecimal.ZERO) > 0)
				.sorted(POR_VENCIMIENTO)
				.toList();
	}

	private LoteDisponibleDTO aDto(LoteConSaldo candidato, Producto producto, LocalDate hoy) {
		Lote lote = candidato.lote();
		LoteDisponibleDTO dto = new LoteDisponibleDTO();
		dto.setIdLote(lote.getIdLote());
		dto.setIdProducto(producto.getIdProducto());
		dto.setProducto(producto.getNombre());
		dto.setCostoUnitario(lote.getCostoUnitario());
		dto.setFechaVencimiento(lote.getFechaVencimiento());
		dto.setSaldo(candidato.saldo());
		dto.setVencido(lote.getFechaVencimiento() != null && lote.getFechaVencimiento().isBefore(hoy));
		return dto;
	}
}
