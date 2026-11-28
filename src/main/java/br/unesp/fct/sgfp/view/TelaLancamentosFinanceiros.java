package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;

/**
 * Tela principal de lançamentos financeiros derivada do Astah (Seção 3.1.4).
 * Suporta listagem, detalhamento, seleção para exclusão e confirmação de previsões.
 */
public class TelaLancamentosFinanceiros {

	private LancamentoFinanceiro lancamentoConfirmacao;
	private LancamentoFinanceiro lancamentoDetalhado;
	private ContaBancaria contaAtualizada;
	private String mensagemErro;
	private boolean atualizada;

	public void exibirMensagemConfirmacao(LancamentoFinanceiro lancamento) {
		this.lancamentoConfirmacao = lancamento;
		this.mensagemErro = null;
	}

	public void exibirMensagemErro(String mensagem) {
		this.mensagemErro = mensagem;
	}

	public void atualizarVisualizacao(ContaBancaria conta) {
		this.contaAtualizada = conta;
		this.atualizada = true;
		this.mensagemErro = null;
	}

	public void exibirDetalhes(LancamentoFinanceiro lancamento) {
		this.lancamentoDetalhado = lancamento;
	}

	public LancamentoFinanceiro getLancamentoConfirmacao() {
		return lancamentoConfirmacao;
	}

	public LancamentoFinanceiro getLancamentoDetalhado() {
		return lancamentoDetalhado;
	}

	public ContaBancaria getContaAtualizada() {
		return contaAtualizada;
	}

	public String getMensagemErro() {
		return mensagemErro;
	}

	public boolean isAtualizada() {
		return atualizada;
	}

}
