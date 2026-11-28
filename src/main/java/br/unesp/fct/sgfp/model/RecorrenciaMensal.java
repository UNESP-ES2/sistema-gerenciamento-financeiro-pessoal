package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Representa uma regra de lançamento financeiro recorrente mensal derivada do Astah (Seção 3.1.4).
 * DESVIO DCD (Astah Sprint 2):
 * - Adota BigDecimal no lugar de float para cumprir RNF4.1;
 * - Adota LocalDate no lugar de Date para dataInicial;
 * - Inclui identificador, descricao e status ("ativa"/"encerrada") exigidos por RF4.8, RF4.13, RF4.14 e RF4.24;
 * - Corrige assinatura de setStatus("encerrada":int) do DCD para setStatus(String).
 */
public class RecorrenciaMensal {

	private int identificador;
	private String natureza;
	private BigDecimal valor;
	private ContaBancaria conta;
	private LocalDate dataInicial;
	private int diaDeRepeticao;
	private String descricao;
	private String status = "ativa";

	public RecorrenciaMensal() {
	}

	public RecorrenciaMensal(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaDeRepeticao, String descricao) {
		this.natureza = natureza != null ? natureza.trim().toLowerCase() : null;
		setValor(valor);
		this.conta = conta;
		this.dataInicial = dataInicial;
		this.diaDeRepeticao = diaDeRepeticao;
		this.descricao = descricao;
		this.status = "ativa";
	}

	/**
	 * Cria e persiste uma nova recorrência mensal ativa (Diagrama Cadastrar Recorrência, RF4.8, RNF3.1).
	 */
	public static RecorrenciaMensal criar(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao) {
		return criar(natureza, valor, conta, dataInicial, diaRepeticao, descricao, new RepositorioDeRecorrencias());
	}

	public static RecorrenciaMensal criar(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao, RepositorioDeRecorrencias repositorio) {
		RecorrenciaMensal recorrencia = new RecorrenciaMensal(natureza, valor, conta, dataInicial, diaRepeticao, descricao);
		recorrencia.setStatus("ativa");
		if (repositorio != null) {
			repositorio.salvarRecorrencia(recorrencia);
		}
		return recorrencia;
	}

	/**
	 * Obtém todas as recorrências cadastradas no repositório SQLite (Diagrama Acessar Gerenciamento de Recorrências).
	 */
	public static ArrayList<RecorrenciaMensal> obterRecorrencias() {
		return obterRecorrencias(new RepositorioDeRecorrencias(), null);
	}

	public static ArrayList<RecorrenciaMensal> obterRecorrencias(RepositorioDeRecorrencias repositorio,
			List<ContaBancaria> contasConhecidas) {
		RepositorioDeRecorrencias repo = repositorio != null ? repositorio : new RepositorioDeRecorrencias();
		return repo.obterRecorrencias(contasConhecidas);
	}

	/**
	 * Atualiza valor, descrição e dia de repetição in-place preservando natureza, conta e histórico (RF4.13, RF4.25).
	 */
	public void atualizarRecorrencia(BigDecimal valor, String descricao, int diaRepeticao) {
		atualizarRecorrencia(valor, descricao, diaRepeticao, null);
	}

	public void atualizarRecorrencia(BigDecimal valor, String descricao, int diaRepeticao,
			RepositorioDeRecorrencias repositorio) {
		setValor(valor);
		this.descricao = descricao;
		this.diaDeRepeticao = diaRepeticao;
		if (repositorio != null && this.identificador > 0) {
			repositorio.atualizarRecorrencia(this);
		}
	}

	/**
	 * Calcula a data efetiva no mês alvo ajustando dias 29, 30 ou 31 ao último dia válido sem alterar a configuração (RF4.23.1).
	 */
	public static LocalDate calcularDataNoMes(YearMonth mesAlvo, int diaRepeticao) {
		int diaLimitado = Math.min(Math.max(diaRepeticao, 1), mesAlvo.lengthOfMonth());
		return mesAlvo.atDay(diaLimitado);
	}

	public LocalDate calcularDataOcorrenciaNoMes(YearMonth mesAlvo) {
		return calcularDataNoMes(mesAlvo, this.diaDeRepeticao);
	}

	/**
	 * Calcula a primeira data mensal de ocorrência igual ou posterior à data inicial, sem retroatividade (RF4.26).
	 */
	public LocalDate calcularPrimeiraDataOcorrencia() {
		if (dataInicial == null) {
			return null;
		}
		YearMonth mesInicial = YearMonth.from(dataInicial);
		LocalDate candidata = calcularDataOcorrenciaNoMes(mesInicial);
		if (candidata.isBefore(dataInicial)) {
			return calcularDataOcorrenciaNoMes(mesInicial.plusMonths(1));
		}
		return candidata;
	}

	public boolean isAtiva() {
		return "ativa".equalsIgnoreCase(status);
	}

	public int getIdentificador() {
		return identificador;
	}

	public void setIdentificador(int identificador) {
		this.identificador = identificador;
	}

	public String getNatureza() {
		return natureza;
	}

	public void setNatureza(String natureza) {
		this.natureza = natureza != null ? natureza.trim().toLowerCase() : null;
	}

	public BigDecimal getValor() {
		return valor;
	}

	public void setValor(BigDecimal valor) {
		this.valor = ContaBancaria.normalizarValorMonetario(valor);
	}

	public ContaBancaria getConta() {
		return conta;
	}

	public void setConta(ContaBancaria conta) {
		this.conta = conta;
	}

	public LocalDate getDataInicial() {
		return dataInicial;
	}

	public void setDataInicial(LocalDate dataInicial) {
		this.dataInicial = dataInicial;
	}

	public int getDiaDeRepeticao() {
		return diaDeRepeticao;
	}

	public void setDiaDeRepeticao(int diaDeRepeticao) {
		this.diaDeRepeticao = diaDeRepeticao;
	}

	public String getDescricao() {
		return descricao;
	}

	public void setDescricao(String descricao) {
		this.descricao = descricao;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status != null ? status.trim().toLowerCase() : null;
	}

}
