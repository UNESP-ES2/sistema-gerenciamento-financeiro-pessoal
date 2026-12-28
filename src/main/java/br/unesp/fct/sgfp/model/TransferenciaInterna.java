package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Representa uma transferência interna entre duas contas bancárias ativas e distintas (Seção 3.1.4).
 * DESVIO DCD (Astah Sprint 2): adicionados atributos valor (BigDecimal) e situacao ("realizado") omitidos no DCD,
 * conforme RF4.7, RN11 e RNF4.1.
 */
public class TransferenciaInterna extends LancamentoFinanceiro {

	private ContaBancaria contaOrigem;
	private ContaBancaria contaDestino;

	public TransferenciaInterna() {
		setNatureza("transferência interna");
		setSituacao("realizado");
	}

	public TransferenciaInterna(BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		setValor(valor);
		setNatureza("transferência interna");
		setSituacao("realizado");
		setDataEvento(dataDeRealizacao);
		if (dataDeRealizacao != null) {
			setCompetencia(YearMonth.from(dataDeRealizacao));
		}
		this.contaOrigem = contaOrigem;
		this.contaDestino = contaDestino;
	}

	public ContaBancaria getContaOrigem() {
		return contaOrigem;
	}

	public void setContaOrigem(ContaBancaria contaOrigem) {
		this.contaOrigem = contaOrigem;
	}

	public ContaBancaria getContaDestino() {
		return contaDestino;
	}

	public void setContaDestino(ContaBancaria contaDestino) {
		this.contaDestino = contaDestino;
	}

	public LocalDate getDataDeRealizacao() {
		return getDataEvento();
	}

	public void setDataDeRealizacao(LocalDate dataDeRealizacao) {
		setDataEvento(dataDeRealizacao);
		if (dataDeRealizacao != null) {
			setCompetencia(YearMonth.from(dataDeRealizacao));
		}
	}

}
