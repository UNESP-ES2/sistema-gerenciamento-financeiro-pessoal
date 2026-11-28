package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

/**
 * Representa um lançamento financeiro comum (receita ou despesa) em conta bancária (Seção 3.1.4).
 * DESVIO DCD (Astah Sprint 2): utiliza BigDecimal (RNF4.1) em vez de float e associa a ContaBancaria vinculada (RF4.17).
 */
public class Registro extends LancamentoFinanceiro {

	private LocalTime horario;
	private ContaBancaria conta;

	public Registro() {
	}

	public Registro(BigDecimal valor, String natureza, String situacao, LocalDate dataPrevistaRealizacao,
			YearMonth competencia, LocalTime horario, String descricao, ContaBancaria conta) {
		setValor(valor);
		setNatureza(natureza != null ? natureza.trim().toLowerCase() : null);
		setSituacao(normalizarSituacao(situacao));
		setDataEvento(dataPrevistaRealizacao);
		if (competencia != null) {
			setCompetencia(competencia);
		} else if (dataPrevistaRealizacao != null) {
			setCompetencia(YearMonth.from(dataPrevistaRealizacao));
		}
		this.horario = horario;
		setDescricao(descricao);
		this.conta = conta;
	}

	public static String normalizarSituacao(String situacao) {
		if (situacao == null) return null;
		String limpo = situacao.trim().toLowerCase();
		if (limpo.equals("prevista")) return "previsto";
		if (limpo.equals("realizada")) return "realizado";
		if (limpo.equals("cancelada")) return "cancelado";
		return limpo;
	}

	public LocalTime getHorario() {
		return horario;
	}

	public void setHorario(LocalTime horario) {
		this.horario = horario;
	}

	public LocalDate getDataPrevistaRealizacao() {
		return getDataEvento();
	}

	public void setDataPrevistaRealizacao(LocalDate dataPrevistaRealizacao) {
		setDataEvento(dataPrevistaRealizacao);
	}

	public ContaBancaria getConta() {
		return conta;
	}

	public void setConta(ContaBancaria conta) {
		this.conta = conta;
	}

}
