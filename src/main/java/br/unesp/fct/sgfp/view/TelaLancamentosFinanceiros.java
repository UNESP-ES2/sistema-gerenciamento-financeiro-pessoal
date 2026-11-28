package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.CompraEmCartao;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;

import java.time.YearMonth;
import java.util.ArrayList;

/**
 * Tela principal de lançamentos financeiros derivada do Astah (Seção 3.1.4).
 * Suporta listagem filtrada/por conta/por cartão, detalhamento, seleção para exclusão e confirmação de previsões.
 * DESVIO DCD (Astah Sprint 2): corrige typo botarListarLançamentosFinanceiros -> botaoListarLancamentosFinanceiros.
 */
public class TelaLancamentosFinanceiros {

	private ControladorLancamentoFinanceiro controlador;
	private LancamentoFinanceiro lancamentoConfirmacao;
	private LancamentoFinanceiro lancamentoDetalhado;
	private ContaBancaria contaAtualizada;
	private ArrayList<LancamentoFinanceiro> lancamentosExibidos = new ArrayList<>();
	private ArrayList<CompraEmCartao> comprasCartaoExibidas = new ArrayList<>();
	private String mensagemErro;
	private boolean atualizada;

	public TelaLancamentosFinanceiros() {
	}

	public TelaLancamentosFinanceiros(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (controlador != null) {
			controlador.setTelaLancamentosFinanceiros(this);
		}
	}

	public void setControlador(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (controlador != null) {
			controlador.setTelaLancamentosFinanceiros(this);
		}
	}

	public ArrayList<LancamentoFinanceiro> botaoListarLancamentosFinanceiros(String filtro, int mes) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de lançamentos não configurado.");
			return new ArrayList<>();
		}
		this.lancamentosExibidos = controlador.consultarLancamentosFinanceiros(filtro, mes);
		this.mensagemErro = null;
		return this.lancamentosExibidos;
	}

	public ArrayList<LancamentoFinanceiro> botaoListarLancamentosFinanceiros(String filtro, YearMonth competencia) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de lançamentos não configurado.");
			return new ArrayList<>();
		}
		this.lancamentosExibidos = controlador.consultarLancamentosFinanceiros(filtro, competencia);
		this.mensagemErro = null;
		return this.lancamentosExibidos;
	}

	public ArrayList<LancamentoFinanceiro> botaoListarLancamentosFinanceiros(ContaBancaria conta) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de lançamentos não configurado.");
			return new ArrayList<>();
		}
		this.lancamentosExibidos = controlador.consultarLancamentosFinanceirosDeContaSelecionada(conta);
		this.mensagemErro = null;
		return this.lancamentosExibidos;
	}

	public LancamentoFinanceiro botaoVisualizarDetalhes(int identificarDoLancamentoFinanceiroSelecionado) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de lançamentos não configurado.");
			return null;
		}
		LancamentoFinanceiro detalhes = controlador.encontrarDetalhes(identificarDoLancamentoFinanceiroSelecionado);
		if (detalhes != null) {
			exibirDetalhes(detalhes);
		} else {
			this.lancamentoDetalhado = null;
			exibirMensagemErro("Lançamento financeiro não encontrado.");
		}
		return detalhes;
	}

	public ArrayList<CompraEmCartao> botaoExibirLancamentosDoCartao(int identificadorCartao) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de lançamentos não configurado.");
			return new ArrayList<>();
		}
		this.comprasCartaoExibidas = controlador.exibirLancamentosDoCartaoSelecionado(identificadorCartao);
		this.mensagemErro = null;
		return this.comprasCartaoExibidas;
	}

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
		this.mensagemErro = null;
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

	public ArrayList<LancamentoFinanceiro> getLancamentosExibidos() {
		return lancamentosExibidos;
	}

	public ArrayList<CompraEmCartao> getComprasCartaoExibidas() {
		return comprasCartaoExibidas;
	}

	public String getMensagemErro() {
		return mensagemErro;
	}

	public boolean isAtualizada() {
		return atualizada;
	}

}
