package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;

/**
 * Tela de seleção de tipo de lançamento financeiro derivada do Astah (Seção 3.1.4).
 */
public class TelaRegistrarLancamentoFinanceiro {

	private ControladorLancamentoFinanceiro controlador;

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
		botaoEscolher("registro");
		trocarParaModal("/br/unesp/fct/sgfp/modal-registrar-lancamento.fxml", "SGFP - Registrar Lançamento");
	}

	@FXML
	public void acaoEscolherTransferencia() {
		botaoEscolher("transferência interna");
		trocarParaModal("/br/unesp/fct/sgfp/modal-registrar-transferencia.fxml", "SGFP - Registrar Transferência Interna");
	}

	@FXML
	public void acaoCancelar() {
		fecharJanelaAtual();
	}

	private void trocarParaModal(String caminhoFxml, String titulo) {
		Window owner = (rootEscolher != null && rootEscolher.getScene() != null)
				? ((Stage) rootEscolher.getScene().getWindow()).getOwner()
				: null;
		fecharJanelaAtual();
		try {
			FXMLLoader loader = new FXMLLoader(getClass().getResource(caminhoFxml));
			Parent raiz = loader.load();
			Stage stage = new Stage();
			stage.setTitle(titulo);
			stage.initModality(Modality.WINDOW_MODAL);
			if (owner != null) {
				stage.initOwner(owner);
			}
			stage.setScene(new Scene(raiz));
			stage.centerOnScreen();
			stage.showAndWait();
		} catch (IOException e) {
			System.err.println("Erro ao abrir modal [" + caminhoFxml + "]: " + e.getMessage());
			e.printStackTrace();
		}
	}

	private void fecharJanelaAtual() {
		if (rootEscolher != null && rootEscolher.getScene() != null && rootEscolher.getScene().getWindow() != null) {
			((Stage) rootEscolher.getScene().getWindow()).close();
		}
	}

}
