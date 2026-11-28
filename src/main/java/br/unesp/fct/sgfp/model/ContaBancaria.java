package br.unesp.fct.sgfp.model;

import java.util.Date;

/**
 * Esqueleto da classe ContaBancaria gerado a partir do Astah (DCD).
 * Ajustada como classe base abstrata para permitir a herança polimórfica das modalidades.
 */
public abstract class ContaBancaria {

	private String nomeDaContaBancaria;

	private String tipo;

	private Float saldo;

	private Date dataDeReferencia;

	private String status;

	private boolean possuiMovimentacoes = false;

	private boolean possuiCartoesVinculados = false;

	private boolean periodoAberto = true;

	/**
	 * Valida entradas para contas bancárias (Conta Corrente e Poupança) e retorna a mensagem específica de erro, ou null se válido.
	 * Atende a RF3.1.1, RF3.1.1.1, RF3.1.2, RF3.1.2.1, RN03 e RN04.
	 */
	public static String obterErroValidacao(String nomeDaContaBancaria, String tipo, Float saldo, Date dataDeReferencia,
			String nomeDoBanco, int numeroDaAgencia, int numeroDaConta) {
		String erroNome = validarNomeIdentificacao(nomeDaContaBancaria);
		if (erroNome != null) {
			return erroNome;
		}
		if (tipo == null || (!tipo.equalsIgnoreCase("conta corrente") && !tipo.equalsIgnoreCase("poupanca") && !tipo.equalsIgnoreCase("poupança"))) {
			return "Selecione uma modalidade válida para a conta bancária.";
		}
		if (saldo == null || Float.isNaN(saldo) || Float.isInfinite(saldo)) {
			return "Informe um saldo inicial válido."; // RN04
		}
		if (dataDeReferencia == null) {
			return "Informe a data de referência da conta."; // RN04
		}
		if (nomeDoBanco == null || nomeDoBanco.trim().length() < 2 || nomeDoBanco.trim().length() > 40) {
			return "O campo 'nome do banco' não está seguindo a formatação correta (deve conter entre 2 e 40 caracteres)."; // RF3.1.2 / RF3.1.2.1
		}
		if (numeroDaAgencia <= 0 || String.valueOf(numeroDaAgencia).length() > 6) {
			return "O campo 'número da agência' não está seguindo a formatação correta (somente dígitos, de 1 a 6 caracteres)."; // RF3.1.2 / RF3.1.2.1
		}
		if (numeroDaConta <= 0) {
			return "O campo 'número da conta' não está seguindo a formatação correta (somente dígitos positivos, de 1 a 12 caracteres)."; // RF3.1.2 / RF3.1.2.1
		}
		return null;
	}

	/**
	 * Valida entradas para carteira de dinheiro e retorna a mensagem específica de erro, ou null se válido.
	 * Atende a RF3.1.1, RF3.1.1.1, RN02 e RN04.
	 */
	public static String obterErroValidacao(String nomeDaContaBancaria, String tipo, Float saldo, Date dataDeReferencia) {
		String erroNome = validarNomeIdentificacao(nomeDaContaBancaria);
		if (erroNome != null) {
			return erroNome;
		}
		if (tipo == null || !tipo.equalsIgnoreCase("carteira de dinheiro")) {
			return "Selecione uma modalidade válida para a carteira.";
		}
		if (saldo == null || Float.isNaN(saldo) || Float.isInfinite(saldo)) {
			return "Informe um saldo inicial válido."; // RN04
		}
		if (dataDeReferencia == null) {
			return "Informe a data de referência da carteira."; // RN04
		}
		if (saldo < 0) {
			return "O saldo inicial da carteira de dinheiro não pode ser negativo."; // RN02
		}
		return null;
	}

	private static String validarNomeIdentificacao(String nomeDaContaBancaria) {
		if (nomeDaContaBancaria == null || nomeDaContaBancaria.trim().isEmpty()) {
			return "O campo 'nome de identificação' não está seguindo a formatação correta (deve conter apenas letras, entre 4 e 18 caracteres).";
		}
		String limpo = nomeDaContaBancaria.trim();
		if (limpo.length() < 4 || limpo.length() > 18 || !limpo.matches("^[a-zA-ZÀ-ÿ]+$")) {
			return "O campo 'nome de identificação' não está seguindo a formatação correta (deve conter apenas letras, entre 4 e 18 caracteres).";
		}
		return null;
	}

	/**
	 * Valida entradas para contas bancárias (Conta Corrente e Poupança).
	 * Atende a RF3.1.1, RF3.1.2, RN03 e RN04.
	 */
	public static boolean validarEntradas(String nomeDaContaBancaria, String tipo, Float saldo, Date dataDeReferencia,
			String nomeDoBanco, int numeroDaAgencia, int numeroDaConta) {
		return obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta) == null;
	}

	/**
	 * Valida entradas para carteira de dinheiro.
	 * Atende a RF3.1.1, RN02 e RN04.
	 */
	public static boolean validarEntradas(String nomeDaContaBancaria, String tipo, Float saldo, Date dataDeReferencia) {
		return obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia) == null;
	}

	public void validarEntradas() {
		// Método sem argumentos mantido do esqueleto do DCD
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

	public Float getSaldo() {
		return saldo;
	}

	public void setSaldo(Float saldo) {
		this.saldo = saldo;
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
