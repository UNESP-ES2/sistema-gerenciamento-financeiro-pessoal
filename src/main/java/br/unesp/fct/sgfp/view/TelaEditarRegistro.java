package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaBancaria;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

/**
 * Tela de edição de lançamento financeiro comum derivada do Astah (Seção 3.1.4).
 */
public class TelaEditarRegistro {

	private ControladorLancamentoFinanceiro controlador;
	private boolean confirmado;
	private String mensagemErro;

	public TelaEditarRegistro() {
	}

	public TelaEditarRegistro(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaEditarRegistro(this);
		}
	}

	public boolean isConfirmado() {
		return confirmado;
	}

	public String getMensagemErro() {
		return mensagemErro;
	}

	public void exibirMensagemErro(String mensagem) {
		this.confirmado = false;
		this.mensagemErro = mensagem;
	}

	public void exibirMensagemConfirmacao() {
		this.confirmado = true;
		this.mensagemErro = null;
	}

	public boolean botaoEditarLancamentoFinanceiro(int idLancamento, BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, LocalTime horario,
			String descricao, ContaBancaria conta) {
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
		}
		controlador.setTelaEditarRegistro(this);
		return controlador.editarRegistroFinanceiro(idLancamento, valor, natureza, situacao, dataPrevistaRealizacao,
				competencia, horario, descricao, conta);
	}

}
