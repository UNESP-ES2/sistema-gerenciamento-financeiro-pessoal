package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Representa uma compra realizada à vista ou parcelada em cartão de crédito (Seção 3.1.4).
 * DESVIO DCD (Astah Sprint 2): utiliza BigDecimal (RNF4.1) em vez de float/boolean e calcula parcelas segundo RN14.
 */
public class CompraEmCartao extends LancamentoFinanceiro {

	private Cartao cartao;
	private int quantidadeDeParcelas;
	private List<BigDecimal> parcelas = new ArrayList<>();

	public CompraEmCartao() {
		setNatureza("compra em cartão");
		setSituacao("realizado");
	}

	public CompraEmCartao(Cartao cartao, BigDecimal valorTotal, LocalDate dataDaCompra,
			int quantidadeDeParcelas, String descricao) {
		setValor(valorTotal);
		setNatureza("compra em cartão");
		setSituacao("realizado");
		setDataEvento(dataDaCompra);
		if (dataDaCompra != null) {
			setCompetencia(YearMonth.from(dataDaCompra));
		}
		setDescricao(descricao);
		this.cartao = cartao;
		this.quantidadeDeParcelas = quantidadeDeParcelas;
		this.parcelas = calcularParcelas(getValor(), quantidadeDeParcelas);
	}

	/**
	 * Calcula as parcelas truncando a parcela-base na segunda casa decimal e somando a diferença à primeira parcela (RF5.4, RN14).
	 */
	public static List<BigDecimal> calcularParcelas(BigDecimal valorTotal, int quantidadeParcelas) {
		List<BigDecimal> resultado = new ArrayList<>();
		if (valorTotal == null || quantidadeParcelas <= 0) {
			return resultado;
		}
		BigDecimal totalNormalizado = ContaBancaria.normalizarValorMonetario(valorTotal);
		BigDecimal qtd = BigDecimal.valueOf(quantidadeParcelas);
		BigDecimal parcelaBase = totalNormalizado.divide(qtd, 2, RoundingMode.DOWN);
		BigDecimal somaBase = parcelaBase.multiply(qtd);
		BigDecimal diferenca = totalNormalizado.subtract(somaBase);
		BigDecimal primeiraParcela = parcelaBase.add(diferenca).setScale(2, RoundingMode.HALF_UP);

		resultado.add(primeiraParcela);
		for (int i = 1; i < quantidadeParcelas; i++) {
			resultado.add(parcelaBase);
		}
		return resultado;
	}

	public Cartao getCartao() {
		return cartao;
	}

	public void setCartao(Cartao cartao) {
		this.cartao = cartao;
	}

	public BigDecimal getValorTotal() {
		return getValor();
	}

	public LocalDate getDataDaCompra() {
		return getDataEvento();
	}

	public int getQuantidadeDeParcelas() {
		return quantidadeDeParcelas;
	}

	public void setQuantidadeDeParcelas(int quantidadeDeParcelas) {
		this.quantidadeDeParcelas = quantidadeDeParcelas;
		this.parcelas = calcularParcelas(getValor(), quantidadeDeParcelas);
	}

	public List<BigDecimal> getParcelas() {
		return Collections.unmodifiableList(parcelas);
	}

}
