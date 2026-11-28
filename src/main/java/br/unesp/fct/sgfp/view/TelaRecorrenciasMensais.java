package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorRecorrenciaMensal;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.RecorrenciaMensal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;

/**
 * Tela de gerenciamento de recorrências mensais derivada do Astah (Seção 3.1.4).
 * Suporta listagem, cadastro, edição e encerramento em modo headless para testes e futura camada JavaFX.
 */
public class TelaRecorrenciasMensais {

	private ControladorRecorrenciaMensal controlador;
	private ArrayList<RecorrenciaMensal> recorrenciasExibidas = new ArrayList<>();
	private String mensagemErro;
	private boolean confirmado;

	public TelaRecorrenciasMensais() {
	}

	public TelaRecorrenciasMensais(ControladorRecorrenciaMensal controlador) {
		this.controlador = controlador;
		if (controlador != null) {
			controlador.setTelaRecorrenciasMensais(this);
		}
	}

	public void setControlador(ControladorRecorrenciaMensal controlador) {
		this.controlador = controlador;
		if (controlador != null) {
			controlador.setTelaRecorrenciasMensais(this);
		}
	}

	public ArrayList<RecorrenciaMensal> acessarGerenciamentoRecorrencias() {
		if (controlador == null) {
			return new ArrayList<>();
		}
		return controlador.acessarGerenciamentoRecorrencias();
	}

	public RecorrenciaMensal botaoCadastrarRecorrencia(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de recorrências não configurado.");
			return null;
		}
		return controlador.cadastrarRecorrencia(natureza, valor, conta, dataInicial, diaRepeticao, descricao);
	}

	public boolean botaoEditarRecorrencia(RecorrenciaMensal recorrencia, BigDecimal valor,
			String descricao, int diaRepeticao) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de recorrências não configurado.");
			return false;
		}
		return controlador.editarRecorrencia(recorrencia, valor, descricao, diaRepeticao);
	}

	public boolean botaoEncerrarRecorrencia(RecorrenciaMensal recorrencia) {
		if (controlador == null) {
			exibirMensagemErro("Controlador de recorrências não configurado.");
			return false;
		}
		return controlador.encerrarRecorrencia(recorrencia);
	}

	public void exibirRecorrencias(ArrayList<RecorrenciaMensal> recorrencias) {
		this.recorrenciasExibidas = recorrencias != null ? new ArrayList<>(recorrencias) : new ArrayList<>();
		this.mensagemErro = null;
	}

	public void exibirMensagemConfirmacao() {
		this.confirmado = true;
		this.mensagemErro = null;
	}

	public void exibirMensagemErro(String mensagem) {
		this.confirmado = false;
		this.mensagemErro = mensagem;
	}

	public ArrayList<RecorrenciaMensal> getRecorrenciasExibidas() {
		return recorrenciasExibidas;
	}

	public boolean isConfirmado() {
		return confirmado;
	}

	public String getMensagemErro() {
		return mensagemErro;
	}

}
