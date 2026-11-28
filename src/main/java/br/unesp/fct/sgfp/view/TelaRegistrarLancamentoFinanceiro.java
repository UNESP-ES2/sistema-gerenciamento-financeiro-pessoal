package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;

/**
 * Tela de seleção de tipo de lançamento financeiro derivada do Astah (Seção 3.1.4).
 */
public class TelaRegistrarLancamentoFinanceiro {

	private ControladorLancamentoFinanceiro controlador;

	public TelaRegistrarLancamentoFinanceiro() {
		this.controlador = new ControladorLancamentoFinanceiro();
	}

	public TelaRegistrarLancamentoFinanceiro(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
	}

	public void botaoEscolher(String tipo) {
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
		}
		controlador.escolherLancamento(tipo);
	}

}
