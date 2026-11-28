package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.TransferenciaInterna;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Tela de cadastro de transferência interna entre contas derivada do Astah (Seção 3.1.4).
 */
public class TelaRegistrarTransferenciaInterna {

	private ControladorLancamentoFinanceiro controlador;
	private boolean exibida;
	private boolean confirmado;
	private String mensagemErro;
	private TransferenciaInterna ultimaTransferencia;

	public TelaRegistrarTransferenciaInterna() {
	}

	public TelaRegistrarTransferenciaInterna(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaTransferencia(this);
		}
	}

	public void exibir() {
		this.exibida = true;
	}

	public boolean isExibida() {
		return exibida;
	}

	public boolean isConfirmado() {
		return confirmado;
	}

	public String getMensagemErro() {
		return mensagemErro;
	}

	public TransferenciaInterna getUltimaTransferencia() {
		return ultimaTransferencia;
	}

	public void exibirMensagemErro(String mensagem) {
		this.confirmado = false;
		this.mensagemErro = mensagem;
	}

	public void exibirMensagemConfirmacao(TransferenciaInterna transferencia) {
		this.confirmado = true;
		this.mensagemErro = null;
		this.ultimaTransferencia = transferencia;
	}

	public TransferenciaInterna botaoRegistrarTransferenciaInterna(BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
		}
		controlador.setTelaTransferencia(this);
		return controlador.registrarTransferenciaInterna(valor, dataDeRealizacao, contaOrigem, contaDestino);
	}

}
