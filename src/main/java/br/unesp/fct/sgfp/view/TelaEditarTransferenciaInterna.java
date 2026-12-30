package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tela de edição de transferência interna derivada do Astah (Seção 3.1.4).
 */
public class TelaEditarTransferenciaInterna {

	private ControladorLancamentoFinanceiro controlador;
	private boolean confirmado;
	private String mensagemErro;
	private int idTransferenciaEmEdicao;

	@FXML
	private ComboBox<ContaBancaria> comboContaOrigem;

	@FXML
	private ComboBox<ContaBancaria> comboContaDestino;

	@FXML
	private TextField campoValor;

	@FXML
	private DatePicker pickerData;

	@FXML
	private Label labelFeedback;

	public TelaEditarTransferenciaInterna() {
	}

	public TelaEditarTransferenciaInterna(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaEditarTransferencia(this);
		}
	}

	@FXML
	public void initialize() {
		obterControlador();
		List<ContaBancaria> ativas = new ArrayList<>();
		PerfilDeUsuario perfil = Sessao.getInstancia().getPerfilAtivo();
		if (perfil != null && perfil.obterContas() != null) {
			for (ContaBancaria c : perfil.obterContas()) {
				if (c != null && c.getStatus() != null
						&& ("ativa".equalsIgnoreCase(c.getStatus().trim()) || "ativo".equalsIgnoreCase(c.getStatus().trim()))) {
					ativas.add(c);
				}
			}
		}
		configurarComboConta(comboContaOrigem, ativas);
		configurarComboConta(comboContaDestino, ativas);
	}

	private void configurarComboConta(ComboBox<ContaBancaria> combo, List<ContaBancaria> contas) {
		if (combo == null) {
			return;
		}
		combo.setConverter(new StringConverter<>() {
			@Override
			public String toString(ContaBancaria c) {
				return c != null ? ResumoMensalDashboard.formatarContaIdentificada(c) : "";
			}

			@Override
			public ContaBancaria fromString(String s) {
				return null;
			}
		});
		combo.setItems(FXCollections.observableArrayList(contas));
	}

	/**
	 * Carrega os dados da transferência interna selecionada para edição (RF4.11, RF4.36).
	 */
	public void carregarTransferencia(TransferenciaInterna transferencia) {
		if (transferencia == null) {
			return;
		}
		this.idTransferenciaEmEdicao = transferencia.getIdentificador();
		if (campoValor != null && transferencia.getValor() != null) {
			campoValor.setText(transferencia.getValor().toPlainString().replace(".", ","));
		}
		if (pickerData != null) {
			pickerData.setValue(transferencia.getDataEvento());
		}
		selecionarPorId(comboContaOrigem, transferencia.getContaOrigem());
		selecionarPorId(comboContaDestino, transferencia.getContaDestino());
	}

	private void selecionarPorId(ComboBox<ContaBancaria> combo, ContaBancaria alvo) {
		if (combo == null || alvo == null) {
			return;
		}
		for (ContaBancaria c : combo.getItems()) {
			if (c.getIdentificador() == alvo.getIdentificador()) {
				combo.setValue(c);
				return;
			}
		}
	}

	@FXML
	public void acaoSalvar() {
		if (!Sessao.getInstancia().isAutenticado()) {
			exibirMensagemErro("É necessário estar autenticado para editar transferências.");
			return;
		}
		limparDestaquesErro();
		boolean faltando = false;

		ContaBancaria origem = comboContaOrigem != null ? comboContaOrigem.getValue() : null;
		ContaBancaria destino = comboContaDestino != null ? comboContaDestino.getValue() : null;
		if (origem == null) {
			marcarErroCampo(comboContaOrigem);
			faltando = true;
		}
		if (destino == null) {
			marcarErroCampo(comboContaDestino);
			faltando = true;
		}

		String textoValor = campoValor != null ? campoValor.getText() : null;
		BigDecimal valor = ResumoMensalDashboard.parseValorMonetario(textoValor);
		if (textoValor == null || textoValor.trim().isEmpty()) {
			marcarErroCampo(campoValor);
			faltando = true;
		}

		LocalDate data = pickerData != null ? pickerData.getValue() : null;
		if (data == null) {
			marcarErroCampo(pickerData);
			faltando = true;
		}

		if (faltando) {
			exibirMensagemErro("Preencha todos os campos obrigatórios destacados.");
			return;
		}
		if (valor == null) {
			marcarErroCampo(campoValor);
			exibirMensagemErro("Informe um valor monetário válido em reais.");
			return;
		}

		String erroDominio = obterControlador().obterErroValidacaoTransferencia(valor, data, origem, destino);
		if (erroDominio != null) {
			exibirMensagemErro(erroDominio);
			return;
		}

		if (!solicitarConfirmacao("Confirmar Edição de Transferência",
				"Deseja atualizar esta transferência para " + ResumoMensalDashboard.formatarMoeda(valor) + "?")) {
			return;
		}

		if (botaoEditarTransferenciaInterna(idTransferenciaEmEdicao, valor, data, origem, destino) && isConfirmado()) {
			fecharJanela();
		}
	}

	@FXML
	public void acaoCancelar() {
		fecharJanela();
	}

	private ControladorLancamentoFinanceiro obterControlador() {
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
			controlador.setTelaEditarTransferencia(this);
		}
		return controlador;
	}

	private boolean solicitarConfirmacao(String titulo, String mensagem) {
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle(titulo);
		alert.setHeaderText(null);
		alert.setContentText(mensagem);
		Optional<ButtonType> resposta = alert.showAndWait();
		return resposta.isPresent() && resposta.get() == ButtonType.OK;
	}

	private void marcarErroCampo(Control campo) {
		if (campo != null && !campo.getStyleClass().contains("field-error")) {
			campo.getStyleClass().add("field-error");
		}
	}

	private void limparDestaquesErro() {
		Control[] campos = { comboContaOrigem, comboContaDestino, campoValor, pickerData };
		for (Control c : campos) {
			if (c != null) {
				c.getStyleClass().remove("field-error");
			}
		}
	}

	private void fecharJanela() {
		if (campoValor != null && campoValor.getScene() != null && campoValor.getScene().getWindow() != null) {
			((Stage) campoValor.getScene().getWindow()).close();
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
		if (labelFeedback != null) {
			labelFeedback.getStyleClass().removeAll("banner-success");
			if (!labelFeedback.getStyleClass().contains("banner-error")) {
				labelFeedback.getStyleClass().add("banner-error");
			}
			labelFeedback.setText(mensagem);
		}
	}

	public void exibirMensagemConfirmacao() {
		this.confirmado = true;
		this.mensagemErro = null;
		if (labelFeedback != null) {
			labelFeedback.getStyleClass().removeAll("banner-error");
			if (!labelFeedback.getStyleClass().contains("banner-success")) {
				labelFeedback.getStyleClass().add("banner-success");
			}
			labelFeedback.setText("Transferência atualizada com sucesso!");
		}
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
