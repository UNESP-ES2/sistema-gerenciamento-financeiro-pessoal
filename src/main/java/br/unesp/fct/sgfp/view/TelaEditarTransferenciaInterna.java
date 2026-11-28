package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaBancaria;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Tela de edição de transferência interna derivada do Astah (Seção 3.1.4).
 */
public class TelaEditarTransferenciaInterna {

	private ControladorLancamentoFinanceiro controlador;
	private boolean confirmado;
	private String mensagemErro;

	public TelaEditarTransferenciaInterna() {
	}

	public TelaEditarTransferenciaInterna(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaEditarTransferencia(this);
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

	public boolean botaoEditarTransferenciaInterna(int idTransferencia, BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
		}
		controlador.setTelaEditarTransferencia(this);
		return controlador.editarTransferenciaInterna(idTransferencia, valor, dataDeRealizacao, contaOrigem, contaDestino);
	}

}
