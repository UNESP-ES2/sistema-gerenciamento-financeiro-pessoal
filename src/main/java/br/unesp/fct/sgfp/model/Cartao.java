package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Modelo enxuto de Cartão de Crédito para suportar os fluxos de CompraEmCartao da Seção 3.1.4.
 * DESVIO DCD (Astah Sprint 2): classe Cartao estava vazia no DCD; adicionados atributos mínimos (RF5.1, RF5.5, RF5.8,
 * RN06, RN16) para validar CompraEmCartao antes da entrega completa do Módulo 3.1.5 na Sprint 3.
 */
public class Cartao {

	private int identificador;
	private String nome;
	private String quatroUltimosDigitos;
	private ContaBancaria contaVinculada;
	private YearMonth validade;
	private BigDecimal limiteTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
	private BigDecimal limiteComprometido = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
	private int diaFechamento = 1;
	private int diaVencimento = 10;
	private boolean ativo = true;

	public Cartao() {
	}

	public Cartao(int identificador, String nome, String quatroUltimosDigitos, ContaBancaria contaVinculada,
			YearMonth validade, BigDecimal limiteTotal, int diaFechamento, int diaVencimento, boolean ativo) {
		this.identificador = identificador;
		this.nome = nome;
		this.quatroUltimosDigitos = quatroUltimosDigitos;
		this.contaVinculada = contaVinculada;
		this.validade = validade;
		this.limiteTotal = limiteTotal != null
				? ContaBancaria.normalizarValorMonetario(limiteTotal)
				: BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
		this.limiteComprometido = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
		this.diaFechamento = diaFechamento;
		this.diaVencimento = diaVencimento;
		this.ativo = ativo;
	}

	public BigDecimal getLimiteDisponivel() {
		return ContaBancaria.normalizarValorMonetario(limiteTotal.subtract(limiteComprometido));
	}

	/**
	 * Verifica se o cartão está ativo e dentro da validade MM/AAAA para a data informada (RF5.1.1, RF5.8).
	 */
	public boolean isValidoNaData(LocalDate data) {
		if (!ativo || validade == null || data == null) {
			return false;
		}
		return !validade.isBefore(YearMonth.from(data));
	}

	public void comprometerLimite(BigDecimal valor) {
		if (valor != null) {
			this.limiteComprometido = ContaBancaria.normalizarValorMonetario(
					this.limiteComprometido.add(ContaBancaria.normalizarValorMonetario(valor)));
		}
	}

	public void liberarLimite(BigDecimal valor) {
		if (valor != null) {
			BigDecimal novo = this.limiteComprometido.subtract(ContaBancaria.normalizarValorMonetario(valor));
			this.limiteComprometido = novo.compareTo(BigDecimal.ZERO) < 0
					? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
					: ContaBancaria.normalizarValorMonetario(novo);
		}
	}

	public int getIdentificador() {
		return identificador;
	}

	public void setIdentificador(int identificador) {
		this.identificador = identificador;
	}

	public String getNome() {
		return nome;
	}

	public void setNome(String nome) {
		this.nome = nome;
	}

	public String getQuatroUltimosDigitos() {
		return quatroUltimosDigitos;
	}

	public void setQuatroUltimosDigitos(String quatroUltimosDigitos) {
		this.quatroUltimosDigitos = quatroUltimosDigitos;
	}

	public ContaBancaria getContaVinculada() {
		return contaVinculada;
	}

	public void setContaVinculada(ContaBancaria contaVinculada) {
		this.contaVinculada = contaVinculada;
	}

	public YearMonth getValidade() {
		return validade;
	}

	public void setValidade(YearMonth validade) {
		this.validade = validade;
	}

	public BigDecimal getLimiteTotal() {
		return limiteTotal;
	}

	public void setLimiteTotal(BigDecimal limiteTotal) {
		this.limiteTotal = ContaBancaria.normalizarValorMonetario(limiteTotal);
	}

	public BigDecimal getLimiteComprometido() {
		return limiteComprometido;
	}

	public void setLimiteComprometido(BigDecimal limiteComprometido) {
		this.limiteComprometido = ContaBancaria.normalizarValorMonetario(limiteComprometido);
	}

	public int getDiaFechamento() {
		return diaFechamento;
	}

	public void setDiaFechamento(int diaFechamento) {
		this.diaFechamento = diaFechamento;
	}

	public int getDiaVencimento() {
		return diaVencimento;
	}

	public void setDiaVencimento(int diaVencimento) {
		this.diaVencimento = diaVencimento;
	}

	public boolean isAtivo() {
		return ativo;
	}

	public void setAtivo(boolean ativo) {
		this.ativo = ativo;
	}

}
