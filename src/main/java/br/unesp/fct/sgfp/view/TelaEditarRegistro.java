package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.Sessao;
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
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tela de edição de lançamento financeiro comum derivada do Astah (Seção 3.1.4).
 */
public class TelaEditarRegistro {

	private ControladorLancamentoFinanceiro controlador;
	private boolean confirmado;
	private String mensagemErro;
	private int idLancamentoEmEdicao;

	@FXML
	private ComboBox<String> comboNatureza;

	@FXML
	private ComboBox<String> comboSituacao;

	@FXML
	private ComboBox<ContaBancaria> comboConta;

	@FXML
	private TextField campoValor;

	@FXML
	private DatePicker pickerData;

	@FXML
	private TextField campoHorario;

	@FXML
	private TextField campoDescricao;

	@FXML
	private Label labelFeedback;

	public TelaEditarRegistro() {
	}

	public TelaEditarRegistro(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaEditarRegistro(this);
		}
	}

	@FXML
	public void initialize() {
		obterControlador();
		if (comboNatureza != null) {
			comboNatureza.setItems(FXCollections.observableArrayList("Despesa", "Receita"));
		}
		if (comboSituacao != null) {
			comboSituacao.setItems(FXCollections.observableArrayList("Realizado", "Previsto"));
		}
		if (comboConta != null) {
			comboConta.setConverter(new StringConverter<>() {
				@Override
				public String toString(ContaBancaria c) {
					return c != null ? ResumoMensalDashboard.formatarContaIdentificada(c) : "";
				}

				@Override
				public ContaBancaria fromString(String s) {
					return null;
				}
			});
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
			comboConta.setItems(FXCollections.observableArrayList(ativas));
		}
	}

	/**
	 * Carrega os dados atuais do registro selecionado no modal de edição (RF4.5, RF4.6).
	 */
	public void carregarRegistro(Registro registro) {
		if (registro == null) {
			return;
		}
		this.idLancamentoEmEdicao = registro.getIdentificador();
		if (comboNatureza != null) {
			comboNatureza.setValue("receita".equalsIgnoreCase(registro.getNatureza()) ? "Receita" : "Despesa");
		}
		if (comboSituacao != null) {
			comboSituacao.setValue("previsto".equalsIgnoreCase(registro.getSituacao()) ? "Previsto" : "Realizado");
		}
		if (campoValor != null && registro.getValor() != null) {
			campoValor.setText(registro.getValor().toPlainString().replace(".", ","));
		}
		if (pickerData != null) {
			pickerData.setValue(registro.getDataEvento());
		}
		if (campoHorario != null) {
			campoHorario.setText(registro.getHorario() != null
					? registro.getHorario().format(DateTimeFormatter.ofPattern("HH:mm"))
					: "");
		}
		if (campoDescricao != null) {
			campoDescricao.setText(registro.getDescricao() != null ? registro.getDescricao() : "");
		}
		if (comboConta != null && registro.getConta() != null) {
			for (ContaBancaria c : comboConta.getItems()) {
				if (c.getIdentificador() == registro.getConta().getIdentificador()) {
					comboConta.setValue(c);
					break;
				}
			}
		}
	}

	@FXML
	public void acaoSalvar() {
		if (!Sessao.getInstancia().isAutenticado()) {
			exibirMensagemErro("É necessário estar autenticado para editar lançamentos.");
			return;
		}
		limparDestaquesErro();
		boolean faltando = false;

		String natureza = comboNatureza != null && comboNatureza.getValue() != null
				? comboNatureza.getValue().trim().toLowerCase()
				: null;
		String situacao = comboSituacao != null && comboSituacao.getValue() != null
				? comboSituacao.getValue().trim().toLowerCase()
				: null;
		ContaBancaria conta = comboConta != null ? comboConta.getValue() : null;
		if (conta == null) {
			marcarErroCampo(comboConta);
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

		LocalTime horario = null;
		if (campoHorario != null && campoHorario.getText() != null && !campoHorario.getText().trim().isEmpty()) {
			try {
				horario = LocalTime.parse(campoHorario.getText().trim(), DateTimeFormatter.ofPattern("H:mm"));
			} catch (DateTimeParseException e) {
				marcarErroCampo(campoHorario);
				exibirMensagemErro("Informe o horário no formato HH:mm ou deixe em branco.");
				return;
			}
		}

		String descricao = campoDescricao != null && campoDescricao.getText() != null && !campoDescricao.getText().trim().isEmpty()
				? campoDescricao.getText().trim()
				: null;

		String erroDominio = obterControlador().obterErroValidacaoRegistro(
				valor, natureza, situacao, data, YearMonth.from(data), descricao, conta);
		if (erroDominio != null) {
			exibirMensagemErro(erroDominio);
			return;
		}

		if (!solicitarConfirmacao("Confirmar Edição",
				"Deseja salvar as alterações deste lançamento de " + ResumoMensalDashboard.formatarMoeda(valor) + "?")) {
			return;
		}

		if (botaoEditarLancamentoFinanceiro(idLancamentoEmEdicao, valor, natureza, situacao,
				data, YearMonth.from(data), horario, descricao, conta) && isConfirmado()) {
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
			controlador.setTelaEditarRegistro(this);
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
		Control[] campos = { comboNatureza, comboSituacao, comboConta, campoValor, pickerData, campoHorario, campoDescricao };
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
			labelFeedback.setText("Lançamento atualizado com sucesso!");
		}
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
