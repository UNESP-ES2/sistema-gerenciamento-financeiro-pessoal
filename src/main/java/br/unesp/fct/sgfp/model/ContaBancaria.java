package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;

/**
 * Classe base abstrata ContaBancaria derivada do Astah (DCD).
 * DESVIO DCD (Astah Sprint 2):
 * - Adota BigDecimal no lugar de float para cumprir RNF4.1 (proíbe Float/Double em cálculos monetários).
 * - Adota String para número de agência e conta para cumprir RF3.1.2/RN03 (preservar zeros à esquerda e até 12 dígitos).
 */
public abstract class ContaBancaria {

	private int identificador;

	private String nomeDaContaBancaria;

	private String tipo;

	private BigDecimal saldo;

	private BigDecimal saldoInicial;

	private Date dataDeReferencia;

	private String status;

	private boolean possuiMovimentacoes = false;

	private boolean possuiCartoesVinculados = false;

	private boolean periodoAberto = true;

	/**
	 * Normaliza valor monetário para exatamente 2 casas decimais com arredondamento HALF_UP (RNF4.1).
	 */
	public static BigDecimal normalizarValorMonetario(BigDecimal valor) {
		if (valor == null) {
			return null;
		}
		return valor.setScale(2, RoundingMode.HALF_UP);
	}

	/**
	 * Valida entradas para contas bancárias (Conta Corrente e Poupança) e retorna a mensagem específica de erro, ou null se válido.
	 * Atende a RF3.1.1, RF3.1.1.1, RF3.1.2, RF3.1.2.1, RN03 e RN04.
	 */
	public static String obterErroValidacao(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		String erroNome = validarNomeIdentificacao(nomeDaContaBancaria);
		if (erroNome != null) {
			return erroNome;
		}
		if (tipo == null || (!tipo.equalsIgnoreCase("conta corrente") && !tipo.equalsIgnoreCase("poupanca") && !tipo.equalsIgnoreCase("poupança"))) {
			return "Selecione uma modalidade válida para a conta bancária.";
		}
		if (saldo == null) {
			return "Informe um saldo inicial válido."; // RN04
		}
		if (dataDeReferencia == null) {
			return "Informe a data de referência da conta."; // RN04
		}
		if (nomeDoBanco == null || nomeDoBanco.trim().length() < 2 || nomeDoBanco.trim().length() > 40) {
			return "O campo 'nome do banco' não está seguindo a formatação correta (deve conter entre 2 e 40 caracteres)."; // RF3.1.2 / RF3.1.2.1
		}
		if (numeroDaAgencia == null || !numeroDaAgencia.trim().matches("^[0-9]{1,6}$")) {
			return "O campo 'número da agência' não está seguindo a formatação correta (somente dígitos, de 1 a 6 caracteres)."; // RF3.1.2 / RF3.1.2.1
		}
		if (numeroDaConta == null || !numeroDaConta.trim().matches("^[0-9]{1,12}$")) {
			return "O campo 'número da conta' não está seguindo a formatação correta (somente dígitos, de 1 a 12 caracteres)."; // RF3.1.2 / RF3.1.2.1
		}
		return null;
	}

	/**
	 * Valida entradas para carteira de dinheiro e retorna a mensagem específica de erro, ou null se válido.
	 * Atende a RF3.1.1, RF3.1.1.1 e RN04 (admite saldo inicial positivo, zero ou negativo).
	 */
	public static String obterErroValidacao(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		String erroNome = validarNomeIdentificacao(nomeDaContaBancaria);
		if (erroNome != null) {
			return erroNome;
		}
		if (tipo == null || !tipo.equalsIgnoreCase("carteira de dinheiro")) {
			return "Selecione uma modalidade válida para a carteira.";
		}
		if (saldo == null) {
			return "Informe um saldo inicial válido."; // RN04
		}
		if (dataDeReferencia == null) {
			return "Informe a data de referência da carteira."; // RN04
		}
		return null;
	}

	private static String validarNomeIdentificacao(String nomeDaContaBancaria) {
		if (nomeDaContaBancaria == null || nomeDaContaBancaria.trim().isEmpty()) {
			return "O campo 'nome de identificação' não está seguindo a formatação correta (deve conter apenas letras, entre 4 e 18 caracteres).";
		}
		String limpo = nomeDaContaBancaria.trim();
		if (limpo.length() < 4 || limpo.length() > 18 || !limpo.matches("^[\\p{L}]+$")) {
			return "O campo 'nome de identificação' não está seguindo a formatação correta (deve conter apenas letras, entre 4 e 18 caracteres).";
		}
		return null;
	}

	/**
	 * Valida entradas para contas bancárias (Conta Corrente e Poupança).
	 * Atende a RF3.1.1, RF3.1.2, RN03 e RN04.
	 */
	public static boolean validarEntradas(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		return obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta) == null;
	}

	/**
	 * Valida entradas para carteira de dinheiro.
	 * Atende a RF3.1.1, RN02 e RN04.
	 */
	public static boolean validarEntradas(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		return obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia) == null;
	}

	public void validarEntradas() {
		// Método sem argumentos mantido do esqueleto do DCD
	}

	/**
	 * Aumenta o saldo atual da conta com precisão exata (RF4.28, RF4.29, RNF4.1).
	 */
	public void aumentarSaldo(BigDecimal valor) {
		if (valor == null) {
			return;
		}
		BigDecimal atual = this.saldo != null ? this.saldo : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
		this.saldo = normalizarValorMonetario(atual.add(normalizarValorMonetario(valor)));
	}

	/**
	 * Diminui o saldo atual da conta com precisão exata (RF4.27, RF4.28, RNF4.1).
	 */
	public void diminuirSaldo(BigDecimal valor) {
		if (valor == null) {
			return;
		}
		BigDecimal atual = this.saldo != null ? this.saldo : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
		this.saldo = normalizarValorMonetario(atual.subtract(normalizarValorMonetario(valor)));
	}

	/**
	 * Altera o saldo da conta conforme a natureza do lançamento ("receita" ou "despesa") (RF4.27, RF4.29).
	 */
	public void alterarSaldo(BigDecimal valor, String natureza) {
		if (valor == null || natureza == null) {
			return;
		}
		if ("receita".equalsIgnoreCase(natureza.trim())) {
			aumentarSaldo(valor);
		} else if ("despesa".equalsIgnoreCase(natureza.trim())) {
			diminuirSaldo(valor);
		}
	}

	/**
	 * Atualiza o saldo da conta conforme natureza (operação do DCD Sprint 2).
	 */
	public void atualizarSaldo(BigDecimal valor, String natureza) {
		alterarSaldo(valor, natureza);
	}

	/**
	 * Reverte os efeitos de um lançamento anterior sobre o saldo da conta (RF4.6).
	 */
	public void reverterEfeitos(BigDecimal valorAnterior, String natureza) {
		if (valorAnterior == null || natureza == null) {
			return;
		}
		if ("receita".equalsIgnoreCase(natureza.trim())) {
			diminuirSaldo(valorAnterior);
		} else if ("despesa".equalsIgnoreCase(natureza.trim())) {
			aumentarSaldo(valorAnterior);
		}
	}

	public int getIdentificador() {
		return identificador;
	}

	public void setIdentificador(int identificador) {
		this.identificador = identificador;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getNomeDaContaBancaria() {
		return nomeDaContaBancaria;
	}

	public void setNomeDaContaBancaria(String nomeDaContaBancaria) {
		this.nomeDaContaBancaria = nomeDaContaBancaria;
	}

	public String getTipo() {
		return tipo;
	}

	public void setTipo(String tipo) {
		this.tipo = tipo;
	}

	public BigDecimal getSaldo() {
		return saldo;
	}

	public void setSaldo(BigDecimal saldo) {
		this.saldo = normalizarValorMonetario(saldo);
	}

	public BigDecimal getSaldoInicial() {
		return saldoInicial;
	}

	public void setSaldoInicial(BigDecimal saldoInicial) {
		this.saldoInicial = normalizarValorMonetario(saldoInicial);
	}

	public Date getDataDeReferencia() {
		return dataDeReferencia;
	}

	public void setDataDeReferencia(Date dataDeReferencia) {
		this.dataDeReferencia = dataDeReferencia;
	}

	public String getStatus() {
		return status;
	}

	public boolean isAtiva() {
		return status != null && ("ativa".equalsIgnoreCase(status.trim()) || "ativo".equalsIgnoreCase(status.trim()));
	}

	public boolean possuiMovimentacoes() {
		return possuiMovimentacoes;
	}

	public void setPossuiMovimentacoes(boolean possuiMovimentacoes) {
		this.possuiMovimentacoes = possuiMovimentacoes;
	}

	public boolean possuiCartoesVinculados() {
		return possuiCartoesVinculados;
	}

	public void setPossuiCartoesVinculados(boolean possuiCartoesVinculados) {
		this.possuiCartoesVinculados = possuiCartoesVinculados;
	}

	public boolean isPeriodoAberto() {
		return periodoAberto;
	}

	public void setPeriodoAberto(boolean periodoAberto) {
		this.periodoAberto = periodoAberto;
	}

	public boolean possuiVinculosFinanceiros() {
		return possuiMovimentacoes || possuiCartoesVinculados;
	}

}
