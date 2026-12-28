package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Tela de seleção de tipo de lançamento financeiro derivada do Astah (Seção 3.1.4).
 */
public class TelaRegistrarLancamentoFinanceiro {

	private ControladorLancamentoFinanceiro controlador;
	private boolean transicaoConcluida;

	@FXML
	private VBox rootEscolher;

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

	@FXML
	public void acaoEscolherRegistro() {
		if (transicaoConcluida) {
			return;
		}
		botaoEscolher("registro");
		trocarParaModal("/br/unesp/fct/sgfp/modal-registrar-lancamento.fxml", "SGFP - Registrar Lançamento");
	}

	@FXML
	public void acaoEscolherTransferencia() {
		if (transicaoConcluida) {
			return;
		}
		botaoEscolher("transferência interna");
		trocarParaModal("/br/unesp/fct/sgfp/modal-registrar-transferencia.fxml", "SGFP - Registrar Transferência Interna");
	}

	@FXML
	public void acaoCancelar() {
		fecharJanelaAtual();
	}

	private void trocarParaModal(String caminhoFxml, String titulo) {
		if (rootEscolher == null || rootEscolher.getScene() == null
				|| !(rootEscolher.getScene().getWindow() instanceof Stage stageAtual)) {
			return;
		}
		try {
			FXMLLoader loader = new FXMLLoader(getClass().getResource(caminhoFxml));
			Parent raiz = loader.load();
			transicaoConcluida = true;
			stageAtual.setTitle(titulo);
			stageAtual.setScene(new Scene(raiz));
			stageAtual.sizeToScene();
			stageAtual.centerOnScreen();
		} catch (IOException e) {
			transicaoConcluida = false;
			System.getLogger(TelaRegistrarLancamentoFinanceiro.class.getName())
					.log(System.Logger.Level.ERROR, "Erro ao abrir modal [" + caminhoFxml + "]", e);
		}
	}

	private void fecharJanelaAtual() {
		if (rootEscolher != null && rootEscolher.getScene() != null && rootEscolher.getScene().getWindow() != null) {
			((Stage) rootEscolher.getScene().getWindow()).close();
		}
	}

}
