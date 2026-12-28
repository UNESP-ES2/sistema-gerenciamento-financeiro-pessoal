package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.util.Date;

/**
 * Classe ContaCorrente derivada do Astah (DCD).
 * DESVIO DCD (Astah Sprint 2):
 * - numeroDaAgencia e numeroDaConta em String para cumprir RF3.1.2/RN03 (preservar zeros à esquerda e até 12 dígitos).
 * - saldo em BigDecimal para cumprir RNF4.1.
 */
public class ContaCorrente extends ContaBancaria {

	private String nomeDoBanco;

	private String numeroDaAgencia;

	private String numeroDaConta;

	public ContaCorrente() {
	}

	public ContaCorrente(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		BigDecimal valorNormalizado = ContaBancaria.normalizarValorMonetario(saldo);
		setNomeDaContaBancaria(nomeDaContaBancaria);
		setTipo(tipo);
		setSaldo(valorNormalizado);
		setSaldoInicial(valorNormalizado);
		setDataDeReferencia(dataDeReferencia);
		setStatus("ativo");
		this.nomeDoBanco = nomeDoBanco != null ? nomeDoBanco.trim() : null;
		this.numeroDaAgencia = numeroDaAgencia != null ? numeroDaAgencia.trim() : null;
		this.numeroDaConta = numeroDaConta != null ? numeroDaConta.trim() : null;
	}

	/**
	 * Fábrica polimórfica para criação e inicialização de Conta Corrente (RF3.1).
	 */
	public static ContaCorrente criar(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		return new ContaCorrente(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
	}

	public ContaCorrente criar() {
		return new ContaCorrente();
	}

	public String getNomeDoBanco() {
		return nomeDoBanco;
	}

	public void setNomeDoBanco(String nomeDoBanco) {
		this.nomeDoBanco = nomeDoBanco != null ? nomeDoBanco.trim() : null;
	}

	public String getNumeroDaAgencia() {
		return numeroDaAgencia;
	}

	public void setNumeroDaAgencia(String numeroDaAgencia) {
		this.numeroDaAgencia = numeroDaAgencia != null ? numeroDaAgencia.trim() : null;
	}

	public String getNumeroDaConta() {
		return numeroDaConta;
	}

	public void setNumeroDaConta(String numeroDaConta) {
		this.numeroDaConta = numeroDaConta != null ? numeroDaConta.trim() : null;
	}

}
