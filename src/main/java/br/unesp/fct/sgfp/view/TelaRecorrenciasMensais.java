package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorRecorrenciaMensal;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.RecorrenciaMensal;
import br.unesp.fct.sgfp.model.Sessao;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tela de gerenciamento de recorrências mensais derivada do Astah (Seção 3.1.4).
 * Suporta listagem, cadastro, edição e encerramento em modo headless e em interface JavaFX.
 */
public class TelaRecorrenciasMensais {

	private ControladorRecorrenciaMensal controlador;
	private ArrayList<RecorrenciaMensal> recorrenciasExibidas = new ArrayList<>();
	private String mensagemErro;
	private boolean confirmado;
	private RecorrenciaMensal recorrenciaEmEdicao;

	@FXML
	private Label labelTituloFormulario;

	@FXML
	private ComboBox<String> comboNatureza;

	@FXML
	private ComboBox<ContaBancaria> comboConta;

	@FXML
	private TextField campoValor;

	@FXML
	private DatePicker pickerDataInicial;

	@FXML
	private TextField campoDiaRepeticao;

	@FXML
	private TextField campoDescricao;

	@FXML
	private Button botaoSalvarRecorrencia;

	@FXML
	private Label labelFeedback;

	@FXML
	private TableView<RecorrenciaMensal> tabelaRecorrencias;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colId;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colNatureza;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colDescricao;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colConta;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colValor;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colInicio;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colDia;

	@FXML
	private TableColumn<RecorrenciaMensal, String> colStatus;

	private final DateTimeFormatter formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	public TelaRecorrenciasMensais() {
	}

	public TelaRecorrenciasMensais(ControladorRecorrenciaMensal controlador) {
		this.controlador = controlador;
		if (controlador != null) {
			controlador.setTelaRecorrenciasMensais(this);
		}
	}

	@FXML
	public void initialize() {
		if (tabelaRecorrencias == null) {
			return;
		}
		if (!Sessao.getInstancia().isAutenticado()) {
			if (NavegadorCenas.getPalcoPrincipal() != null) {
				NavegadorCenas.irParaAcessoProtegido(NavegadorCenas::irParaRecorrencias);
			}
			return;
		}
		if (controlador == null) {
			controlador = new ControladorRecorrenciaMensal();
			controlador.setTelaRecorrenciasMensais(this);
		}
		PerfilDeUsuario perfil = Sessao.getInstancia().getPerfilAtivo();
		if (perfil != null) {
			perfil.carregarContasDoBanco();
			controlador.setContasReferencia(perfil.obterContas());
		}

		configurarFormulario();
		configurarColunas();
		acessarGerenciamentoRecorrencias();
	}

	private void configurarFormulario() {
		if (comboNatureza != null) {
			comboNatureza.setItems(FXCollections.observableArrayList("Despesa", "Receita"));
			comboNatureza.setValue("Despesa");
		}
		if (pickerDataInicial != null) {
			pickerDataInicial.setValue(LocalDate.now());
		}
		if (campoDiaRepeticao != null) {
			campoDiaRepeticao.setText(String.valueOf(LocalDate.now().getDayOfMonth()));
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
			if (!ativas.isEmpty()) {
				comboConta.getSelectionModel().selectFirst();
			}
		}
	}

	private void configurarColunas() {
		if (colId != null) {
			colId.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null ? String.valueOf(c.getValue().getIdentificador()) : ""));
		}
		if (colNatureza != null) {
			colNatureza.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null && "receita".equalsIgnoreCase(c.getValue().getNatureza()) ? "Receita" : "Despesa"));
		}
		if (colDescricao != null) {
			colDescricao.setCellValueFactory(c -> {
				String desc = c.getValue() != null ? c.getValue().getDescricao() : null;
				return new SimpleStringProperty(desc != null && !desc.isBlank() ? desc : "-");
			});
		}
		if (colConta != null) {
			colConta.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null ? ResumoMensalDashboard.formatarContaIdentificada(c.getValue().getConta()) : "-"));
		}
		if (colValor != null) {
			colValor.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null ? ResumoMensalDashboard.formatarMoeda(c.getValue().getValor()) : "-"));
		}
		if (colInicio != null) {
			colInicio.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null && c.getValue().getDataInicial() != null
							? c.getValue().getDataInicial().format(formatoData)
							: "-"));
		}
		if (colDia != null) {
			colDia.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null ? "Dia " + c.getValue().getDiaDeRepeticao() : "-"));
		}
		if (colStatus != null) {
			colStatus.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null && c.getValue().getStatus() != null
							? c.getValue().getStatus().toUpperCase()
							: "ATIVA"));
			colStatus.setCellFactory(col -> new TableCell<>() {
				@Override
				protected void updateItem(String item, boolean empty) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						setStyle("");
					} else {
						setText(item);
						if ("ATIVA".equalsIgnoreCase(item)) {
							setStyle("-fx-text-fill: #15803D; -fx-font-weight: bold;");
						} else {
							setStyle("-fx-text-fill: #64748B; -fx-font-weight: bold;");
						}
					}
				}
			});
		}
	}

	@FXML
	public void acaoSalvarRecorrencia() {
		limparDestaquesErro();
		boolean faltando = false;

		String textoValor = campoValor != null ? campoValor.getText() : null;
		BigDecimal valor = ResumoMensalDashboard.parseValorMonetario(textoValor);
		if (textoValor == null || textoValor.trim().isEmpty()) {
			marcarErroCampo(campoValor);
			faltando = true;
		}

		Integer diaRepeticao = parseInteiro(campoDiaRepeticao != null ? campoDiaRepeticao.getText() : null);
		if (campoDiaRepeticao == null || campoDiaRepeticao.getText() == null || campoDiaRepeticao.getText().trim().isEmpty()) {
			marcarErroCampo(campoDiaRepeticao);
			faltando = true;
		}

		String descricao = campoDescricao != null && campoDescricao.getText() != null && !campoDescricao.getText().trim().isEmpty()
				? campoDescricao.getText().trim()
				: null;

		if (recorrenciaEmEdicao != null) {
			if (faltando) {
				exibirMensagemErro("Preencha todos os campos obrigatórios destacados.");
				return;
			}
			if (valor == null) {
				marcarErroCampo(campoValor);
				exibirMensagemErro("Informe um valor monetário válido em reais.");
				return;
			}
			if (diaRepeticao == null) {
				marcarErroCampo(campoDiaRepeticao);
				exibirMensagemErro("Informe um dia numérico entre 1 e 31.");
				return;
			}
			if (!solicitarConfirmacao("Confirmar Edição de Recorrência",
					"Deseja atualizar esta recorrência? A alteração refletirá na previsão pendente do mês atual (se houver) e nos meses seguintes.")) {
				return;
			}
			if (botaoEditarRecorrencia(recorrenciaEmEdicao, valor, descricao, diaRepeticao)) {
				String msg = "Recorrência atualizada com sucesso!";
				acaoCancelarEdicao();
				acessarGerenciamentoRecorrencias();
				exibirBanner(msg, "banner-success");
			}
			return;
		}

		ContaBancaria conta = comboConta != null ? comboConta.getValue() : null;
		if (conta == null) {
			marcarErroCampo(comboConta);
			faltando = true;
		}
		LocalDate dataInicial = pickerDataInicial != null ? pickerDataInicial.getValue() : null;
		if (dataInicial == null) {
			marcarErroCampo(pickerDataInicial);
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
		if (diaRepeticao == null) {
			marcarErroCampo(campoDiaRepeticao);
			exibirMensagemErro("Informe um dia numérico entre 1 e 31.");
			return;
		}

		String natureza = comboNatureza != null && comboNatureza.getValue() != null
				? comboNatureza.getValue().trim().toLowerCase()
				: "despesa";

		if (!solicitarConfirmacao("Confirmar Cadastro de Recorrência",
				"Deseja cadastrar esta recorrência mensal de " + ResumoMensalDashboard.formatarMoeda(valor)
						+ " na conta '" + conta.getNomeDaContaBancaria() + "'?")) {
			return;
		}

		RecorrenciaMensal criada = botaoCadastrarRecorrencia(natureza, valor, conta, dataInicial, diaRepeticao, descricao);
		if (criada != null && isConfirmado()) {
			acaoCancelarEdicao();
			acessarGerenciamentoRecorrencias();
			exibirBanner("Recorrência mensal cadastrada com sucesso!", "banner-success");
		}
	}

	@FXML
	public void acaoCarregarEdicao() {
		RecorrenciaMensal selecionada = tabelaRecorrencias != null ? tabelaRecorrencias.getSelectionModel().getSelectedItem() : null;
		if (selecionada == null) {
			exibirBanner("Selecione uma recorrência na tabela para editar.", "banner-warning");
			return;
		}
		if (!selecionada.isAtiva()) {
			exibirBanner("Recorrências já encerradas não podem ser editadas.", "banner-warning");
			return;
		}
		limparDestaquesErro();
		this.recorrenciaEmEdicao = selecionada;
		if (labelTituloFormulario != null) {
			labelTituloFormulario.setText("Editar Recorrência #" + selecionada.getIdentificador());
		}
		if (botaoSalvarRecorrencia != null) {
			botaoSalvarRecorrencia.setText("Salvar Alterações");
		}
		if (comboNatureza != null) {
			comboNatureza.setValue("receita".equalsIgnoreCase(selecionada.getNatureza()) ? "Receita" : "Despesa");
			comboNatureza.setDisable(true);
		}
		if (comboConta != null) {
			if (selecionada.getConta() != null) {
				for (ContaBancaria c : comboConta.getItems()) {
					if (c.getIdentificador() == selecionada.getConta().getIdentificador()) {
						comboConta.setValue(c);
						break;
					}
				}
			}
			comboConta.setDisable(true);
		}
		if (pickerDataInicial != null) {
			pickerDataInicial.setValue(selecionada.getDataInicial());
			pickerDataInicial.setDisable(true);
		}
		if (campoValor != null && selecionada.getValor() != null) {
			campoValor.setText(selecionada.getValor().toPlainString().replace(".", ","));
		}
		if (campoDiaRepeticao != null) {
			campoDiaRepeticao.setText(String.valueOf(selecionada.getDiaDeRepeticao()));
		}
		if (campoDescricao != null) {
			campoDescricao.setText(selecionada.getDescricao() != null ? selecionada.getDescricao() : "");
		}
	}

	@FXML
	public void acaoCancelarEdicao() {
		limparDestaquesErro();
		this.recorrenciaEmEdicao = null;
		if (labelTituloFormulario != null) {
			labelTituloFormulario.setText("Nova Recorrência Mensal");
		}
		if (botaoSalvarRecorrencia != null) {
			botaoSalvarRecorrencia.setText("Cadastrar Recorrência");
		}
		if (comboNatureza != null) {
			comboNatureza.setDisable(false);
		}
		if (comboConta != null) {
			comboConta.setDisable(false);
		}
		if (pickerDataInicial != null) {
			pickerDataInicial.setDisable(false);
			pickerDataInicial.setValue(LocalDate.now());
		}
		if (campoValor != null) {
			campoValor.clear();
		}
		if (campoDiaRepeticao != null) {
			campoDiaRepeticao.setText(String.valueOf(LocalDate.now().getDayOfMonth()));
		}
		if (campoDescricao != null) {
			campoDescricao.clear();
		}
	}

	@FXML
	public void acaoEncerrarSelecionada() {
		RecorrenciaMensal selecionada = tabelaRecorrencias != null ? tabelaRecorrencias.getSelectionModel().getSelectedItem() : null;
		if (selecionada == null) {
			exibirBanner("Selecione uma recorrência na tabela para encerrar.", "banner-warning");
			return;
		}
		if (!selecionada.isAtiva()) {
			exibirBanner("A recorrência selecionada já se encontra encerrada.", "banner-warning");
			return;
		}
		if (!solicitarConfirmacao("Encerrar Recorrência Mensal",
				"Deseja encerrar a recorrência #" + selecionada.getIdentificador()
						+ "? A eventual previsão pendente do mês corrente será cancelada sem excluir seu histórico e nenhuma nova geração ocorrerá nos meses futuros.")) {
			return;
		}
		if (botaoEncerrarRecorrencia(selecionada)) {
			if (recorrenciaEmEdicao != null && recorrenciaEmEdicao.getIdentificador() == selecionada.getIdentificador()) {
				acaoCancelarEdicao();
			}
			acessarGerenciamentoRecorrencias();
			exibirBanner("Recorrência encerrada com sucesso!", "banner-success");
		}
	}

	@FXML
	public void acaoIrParaLancamentos() {
		NavegadorCenas.irParaLancamentos();
	}

	@FXML
	public void acaoVoltarPainel() {
		NavegadorCenas.irParaDashboard();
	}

	private boolean solicitarConfirmacao(String titulo, String mensagem) {
		Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle(titulo);
		alert.setHeaderText(null);
		alert.setContentText(mensagem);
		Optional<ButtonType> resposta = alert.showAndWait();
		return resposta.isPresent() && resposta.get() == ButtonType.OK;
	}

	private Integer parseInteiro(String texto) {
		if (texto == null || texto.trim().isEmpty()) {
			return null;
		}
		try {
			return Integer.parseInt(texto.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void marcarErroCampo(Control campo) {
		if (campo != null && !campo.getStyleClass().contains("field-error")) {
			campo.getStyleClass().add("field-error");
		}
	}

	private void limparDestaquesErro() {
		Control[] campos = { comboNatureza, comboConta, campoValor, pickerDataInicial, campoDiaRepeticao, campoDescricao };
		for (Control c : campos) {
			if (c != null) {
				c.getStyleClass().remove("field-error");
			}
		}
	}

	private void exibirBanner(String mensagem, String classeEstilo) {
		if (labelFeedback == null) {
			return;
		}
		labelFeedback.getStyleClass().removeAll("banner-success", "banner-error", "banner-warning", "banner-info");
		labelFeedback.getStyleClass().add(classeEstilo);
		labelFeedback.setText(mensagem);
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
		if (tabelaRecorrencias != null) {
			tabelaRecorrencias.setItems(FXCollections.observableArrayList(this.recorrenciasExibidas));
			tabelaRecorrencias.refresh();
		}
	}

	public void exibirMensagemConfirmacao() {
		this.confirmado = true;
		this.mensagemErro = null;
		if (labelFeedback != null) {
			exibirBanner("Operação concluída com sucesso!", "banner-success");
		}
	}

	public void exibirMensagemErro(String mensagem) {
		this.confirmado = false;
		this.mensagemErro = mensagem;
		if (labelFeedback != null) {
			exibirBanner(mensagem, "banner-error");
		}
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
