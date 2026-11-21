package com.inventario.demo.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventario.demo.Dto.AlertasDTO;
import com.inventario.demo.Dto.LoteAlertaDTO;
import com.inventario.demo.Dto.StockBajoDTO;
import com.inventario.demo.interfaces.LoteRepository;
import com.inventario.demo.interfaces.ProductoRepository;
import com.inventario.demo.interfacesService.IAlertasService;
import com.inventario.demo.modelo.Lote;
import com.inventario.demo.modelo.Producto;

/**
 * Alertas del panel (ECUS-10). No hay columnas nuevas: el stock bajo sale de
 * comparar el saldo calculado con el mínimo, y las alertas de vencimiento de
 * los lotes con saldo. El aviso es a 60 días (RN16) y un producto vencido no se
 * usa: aparece para darlo de baja (RN17).
 */
@Service
public class AlertasService implements IAlertasService {

	/** Días de aviso antes del vencimiento (RN16). */
	private static final int DIAS_AVISO = 60;

	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final SaldoService saldoService;

	public AlertasService(ProductoRepository productoRepository, LoteRepository loteRepository,
			SaldoService saldoService) {
		this.productoRepository = productoRepository;
		this.loteRepository = loteRepository;
		this.saldoService = saldoService;
	}

	@Override
	@Transactional(readOnly = true)
	public AlertasDTO alertas() {
		AlertasDTO alertas = new AlertasDTO();
		alertas.setStockBajo(stockBajo());

		LocalDate hoy = LocalDate.now();
		Map<Integer, BigDecimal> saldosLote = saldoService.saldosPorLote();
		List<LoteAlertaDTO> porVencer = new ArrayList<>();
		List<LoteAlertaDTO> vencidos = new ArrayList<>();
		for (Lote lote : loteRepository.findByFechaVencimientoIsNotNullOrderByFechaVencimientoAscIdLoteAsc()) {
			BigDecimal saldo = saldosLote.getOrDefault(lote.getIdLote(), BigDecimal.ZERO);
			if (saldo.compareTo(BigDecimal.ZERO) <= 0) {
				continue;
			}
			long dias = ChronoUnit.DAYS.between(hoy, lote.getFechaVencimiento());
			if (dias < 0) {
				vencidos.add(aDto(lote, saldo, dias));
			} else if (dias <= DIAS_AVISO) {
				porVencer.add(aDto(lote, saldo, dias));
			}
		}
		alertas.setPorVencer(porVencer);
		alertas.setVencidos(vencidos);
		return alertas;
	}

	/**
	 * Un mínimo en cero significa "sin control", así que no genera alerta (D47).
	 * Si no, los bienes durables, que no tienen reposición mensual, llenarían el
	 * panel con avisos que nadie va a comprar.
	 */
	private List<StockBajoDTO> stockBajo() {
		Map<Integer, BigDecimal> saldos = saldoService.saldos();
		List<StockBajoDTO> bajo = new ArrayList<>();
		for (Producto producto : productoRepository.findByActivoTrueOrderByNombreAsc()) {
			BigDecimal minimo = producto.getStockMinimo() == null ? BigDecimal.ZERO
					: producto.getStockMinimo();
			if (minimo.compareTo(BigDecimal.ZERO) <= 0) {
				continue;
			}
			BigDecimal stock = saldos.getOrDefault(producto.getIdProducto(), BigDecimal.ZERO);
			if (stock.compareTo(minimo) > 0) {
				continue;
			}
			StockBajoDTO dto = new StockBajoDTO();
			dto.setIdProducto(producto.getIdProducto());
			dto.setNombre(producto.getNombre());
			dto.setUnidad(producto.getUnidad());
			dto.setStock(stock);
			dto.setStockMinimo(minimo);
			dto.setFaltante(minimo.subtract(stock).max(BigDecimal.ZERO));
			bajo.add(dto);
		}
		return bajo;
	}

	private LoteAlertaDTO aDto(Lote lote, BigDecimal saldo, long dias) {
		LoteAlertaDTO dto = new LoteAlertaDTO();
		dto.setIdProducto(lote.getProducto().getIdProducto());
		dto.setProducto(lote.getProducto().getNombre());
		dto.setUnidad(lote.getProducto().getUnidad());
		dto.setIdLote(lote.getIdLote());
		dto.setSaldo(saldo);
		dto.setFechaVencimiento(lote.getFechaVencimiento());
		dto.setDias(dias);
		return dto;
	}
}
