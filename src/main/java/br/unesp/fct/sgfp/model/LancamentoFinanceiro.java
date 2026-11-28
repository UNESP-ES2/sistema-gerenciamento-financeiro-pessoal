package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Superclasse abstrata de lançamentos financeiros derivada do Astah (Seção 3.1.4).
 * DESVIO DCD (Astah Sprint 2): utiliza BigDecimal (RNF4.1) em vez de float e consolida campos comuns de Registro,
 * TransferenciaInterna e CompraEmCartao.
 */
public abstract class LancamentoFinanceiro {

	private static final BigDecimal VALOR_MAXIMO_PERMITIDO = new BigDecimal("999999999999.99");

	private int identificador;
	private BigDecimal valor;
	private String natureza;
	private String situacao;
	private LocalDate dataEvento;
	private YearMonth competencia;
	private String descricao;
	private Integer idPrevisaoOrigem;
	private Integer idRecorrencia;

	/**
	 * Valida valor positivo com até 12 dígitos inteiros e 2 casas decimais (RF4.4.1, RN02, RNF4.1).
	 */
	public static boolean validarValorMonetario(BigDecimal valor) {
		if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
			return false;
		}
		if (valor.stripTrailingZeros().scale() > 2) {
			return false;
		}
		return valor.compareTo(VALOR_MAXIMO_PERMITIDO) <= 0;
	}

	/**
	 * Valida descrição opcional de até 150 caracteres (RF4.1.1, RN09).
	 */
	public static boolean validarDescricao(String descricao) {
		return descricao == null || descricao.length() <= 150;
	}

	/**
	 * Verifica se a competência pertence ao mês/ano corrente (RF4.1, RF4.37, RN25).
	 */
	public static boolean ehMesCorrente(YearMonth competencia) {
		return competencia != null && competencia.equals(YearMonth.now());
	}

	/**
	 * Verifica se a competência pertence a mês anterior ao corrente (RN25, RN26).
	 */
	public static boolean ehMesAnterior(YearMonth competencia) {
		return competencia != null && competencia.isBefore(YearMonth.now());
	}

	/**
	 * Confirma a realização de uma previsão pertencente ao mês corrente in-place (RF4.20).
	 */
	public void confirmarRealizacao(BigDecimal valorDeRealizacao, LocalDate dataDeRealizacao) {
		this.valor = ContaBancaria.normalizarValorMonetario(valorDeRealizacao);
		this.dataEvento = dataDeRealizacao;
		if (dataDeRealizacao != null) {
			this.competencia = YearMonth.from(dataDeRealizacao);
		}
		this.situacao = "realizado";
	}

	/**
	 * Cria novo lançamento realizado no mês corrente vinculado a uma previsão histórica (RF4.12, RF4.20, RN27).
	 */
	public Registro criarRealizadoVinculado(BigDecimal valorDeRealizacao, LocalDate dataDeRealizacao) {
		ContaBancaria conta = (this instanceof Registro r) ? r.getConta() : null;
		YearMonth comp = dataDeRealizacao != null ? YearMonth.from(dataDeRealizacao) : YearMonth.now();
		Registro realizado = new Registro(
				ContaBancaria.normalizarValorMonetario(valorDeRealizacao),
				this.natureza,
				"realizado",
				dataDeRealizacao,
				comp,
				null,
				this.descricao,
				conta
		);
		realizado.setIdPrevisaoOrigem(this.identificador > 0 ? this.identificador : null);
		realizado.setIdRecorrencia(this.idRecorrencia);
		return realizado;
	}

	/**
	 * Busca um lançamento financeiro por identificador no repositório (Seção 3.1.4 - Selecionar/Excluir Lançamento).
	 */
	public static LancamentoFinanceiro buscarLancamentoFinanceiro(int idLancamento) {
		return buscarLancamentoFinanceiro(idLancamento, new RepositorioDeLancamentos(), null);
	}

	public static LancamentoFinanceiro buscarLancamentoFinanceiro(int idLancamento,
			RepositorioDeLancamentos repositorio, List<ContaBancaria> contasConhecidas) {
		RepositorioDeLancamentos repo = repositorio != null ? repositorio : new RepositorioDeLancamentos();
		return repo.buscarPorId(idLancamento, contasConhecidas);
	}

	/**
	 * Remove um lançamento financeiro e persiste os saldos revertidos atomicamente (Seção 3.1.4 - Confirmar Exclusao, RF4.36).
	 */
	public static void removerLancamentoFinanceiro(int idLancamento) {
		removerLancamentoFinanceiro(idLancamento, new RepositorioDeLancamentos());
	}

	public static void removerLancamentoFinanceiro(int idLancamento,
			RepositorioDeLancamentos repositorio, ContaBancaria... contasAfetadas) {
		RepositorioDeLancamentos repo = repositorio != null ? repositorio : new RepositorioDeLancamentos();
		repo.excluirLancamentoComSaldo(idLancamento, contasAfetadas);
	}

	public int getIdentificador() {
		return identificador;
	}

	public void setIdentificador(int identificador) {
		this.identificador = identificador;
	}

	public BigDecimal getValor() {
		return valor;
	}

	public void setValor(BigDecimal valor) {
		this.valor = ContaBancaria.normalizarValorMonetario(valor);
	}

	public String getNatureza() {
		return natureza;
	}

	public void setNatureza(String natureza) {
		this.natureza = natureza;
	}

	public String getSituacao() {
		return situacao;
	}

	public void setSituacao(String situacao) {
		this.situacao = situacao;
	}

	public LocalDate getDataEvento() {
		return dataEvento;
	}

	public void setDataEvento(LocalDate dataEvento) {
		this.dataEvento = dataEvento;
	}

	public YearMonth getCompetencia() {
		return competencia;
	}

	public void setCompetencia(YearMonth competencia) {
		this.competencia = competencia;
	}

	public String getDescricao() {
		return descricao;
	}

	public void setDescricao(String descricao) {
		this.descricao = descricao;
	}

	public Integer getIdPrevisaoOrigem() {
		return idPrevisaoOrigem;
	}

	public void setIdPrevisaoOrigem(Integer idPrevisaoOrigem) {
		this.idPrevisaoOrigem = idPrevisaoOrigem;
	}

	public Integer getIdRecorrencia() {
		return idRecorrencia;
	}

	public void setIdRecorrencia(Integer idRecorrencia) {
		this.idRecorrencia = idRecorrencia;
	}

}
