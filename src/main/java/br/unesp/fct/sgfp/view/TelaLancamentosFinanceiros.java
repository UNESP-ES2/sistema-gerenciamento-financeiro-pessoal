package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.CompraEmCartao;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tela principal de lançamentos financeiros derivada do Astah (Seção 3.1.4).
 * Suporta listagem filtrada/por conta/por cartão, detalhamento, edição, exclusão e confirmação de previsões
 * tanto em modo JavaFX quanto em modo headless para testes JUnit 5.
 * DESVIO DCD (Astah Sprint 2): corrige typo botarListarLançamentosFinanceiros -> botaoListarLancamentosFinanceiros.
 */
public class TelaLancamentosFinanceiros {

	private static final String[] MESES_FILTRO = {
		"Todos os Meses", "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
		"Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
	};

	private ControladorLancamentoFinanceiro controlador;
	private LancamentoFinanceiro lancamentoConfirmacao;
	private LancamentoFinanceiro lancamentoDetalhado;
	private ContaBancaria contaAtualizada;
	private ArrayList<LancamentoFinanceiro> lancamentosExibidos = new ArrayList<>();
	private ArrayList<CompraEmCartao> comprasCartaoExibidas = new ArrayList<>();
	private String mensagemErro;
	private boolean atualizada;
	private ContaBancaria contaPreSelecionada;

	@FXML
	private Label labelCompetenciaAtual;

	@FXML
	private ComboBox<String> comboFiltroNatureza;

	@FXML
	private ComboBox<ContaBancaria> comboFiltroConta;

	@FXML
	private ComboBox<String> comboMes;

	@FXML
	private ComboBox<Integer> comboAno;

	@FXML
	private Label labelFeedback;

	@FXML
	private TableView<LancamentoFinanceiro> tabelaLancamentos;

	@FXML
	private TableColumn<LancamentoFinanceiro, String> colId;

	@FXML
	private TableColumn<LancamentoFinanceiro, String> colData;

	@FXML
	private TableColumn<LancamentoFinanceiro, String> colNatureza;

	@FXML
	private TableColumn<LancamentoFinanceiro, String> colDescricao;

	@FXML
	private TableColumn<LancamentoFinanceiro, String> colConta;

	@FXML
	private TableColumn<LancamentoFinanceiro, String> colSituacao;

	@FXML
	private TableColumn<LancamentoFinanceiro, String> colValor;

	private final DateTimeFormatter formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	public TelaLancamentosFinanceiros() {
	}

	public TelaLancamentosFinanceiros(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (controlador != null) {
			controlador.setTelaLancamentosFinanceiros(this);
		}
	}

	@FXML
	public void initialize() {
		if (tabelaLancamentos == null) {
			return;
		}
		if (!Sessao.getInstancia().isAutenticado()) {
			if (NavegadorCenas.getPalcoPrincipal() != null) {
				NavegadorCenas.irParaAcessoProtegido(NavegadorCenas::irParaLancamentos);
			}
			return;
		}
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
			controlador.setTelaLancamentosFinanceiros(this);
		}

		configurarFiltros();
		configurarColunas();
		aplicarFiltrosECarregarTabela();
	}

	private void configurarFiltros() {
		if (comboFiltroNatureza != null) {
			comboFiltroNatureza.setItems(FXCollections.observableArrayList(
					"Todos", "Receita", "Despesa", "Transferência Interna"));
			comboFiltroNatureza.setValue("Todos");
		}
		if (comboMes != null) {
			comboMes.setItems(FXCollections.observableArrayList(MESES_FILTRO));
			comboMes.setValue(MESES_FILTRO[YearMonth.now().getMonthValue()]);
		}
		if (comboAno != null) {
			int anoAtual = YearMonth.now().getYear();
			comboAno.setItems(FXCollections.observableArrayList(anoAtual - 2, anoAtual - 1, anoAtual, anoAtual + 1));
			comboAno.setValue(anoAtual);
		}
		recarregarFiltroContas();
	}

	private void recarregarFiltroContas() {
		if (comboFiltroConta == null) {
			return;
		}
		ContaBancaria selecionadaAnterior = comboFiltroConta.getValue();
		comboFiltroConta.setConverter(new StringConverter<>() {
			@Override
			public String toString(ContaBancaria c) {
				return c == null ? "Todas as Contas" : ResumoMensalDashboard.formatarContaIdentificada(c);
			}

			@Override
			public ContaBancaria fromString(String s) {
				return null;
			}
		});

		List<ContaBancaria> opcoes = new ArrayList<>();
		opcoes.add(null);
		PerfilDeUsuario perfil = Sessao.getInstancia().getPerfilAtivo();
		if (perfil != null) {
			perfil.carregarContasDoBanco();
			opcoes.addAll(perfil.obterContas());
		}
		comboFiltroConta.setItems(FXCollections.observableArrayList(opcoes));
		if (contaPreSelecionada != null) {
			selecionarContaCombo(contaPreSelecionada);
		} else if (selecionadaAnterior != null) {
			selecionarContaCombo(selecionadaAnterior);
		} else {
			comboFiltroConta.getSelectionModel().selectFirst();
		}
	}

	private void selecionarContaCombo(ContaBancaria alvo) {
		if (comboFiltroConta == null || alvo == null) {
			return;
		}
		for (ContaBancaria item : comboFiltroConta.getItems()) {
			if (item != null && item.getIdentificador() == alvo.getIdentificador()) {
				comboFiltroConta.setValue(item);
				return;
			}
		}
	}

	/**
	 * Pré-seleciona uma conta ao navegar a partir do Dashboard para consultar seu extrato específico (RF2.3, RF4.33).
	 */
	public void preSelecionarConta(ContaBancaria conta) {
		this.contaPreSelecionada = conta;
		if (comboFiltroConta != null && conta != null) {
			selecionarContaCombo(conta);
			if (comboMes != null) {
				comboMes.setValue("Todos os Meses");
			}
			aplicarFiltrosECarregarTabela();
		}
	}

	private void configurarColunas() {
		if (colId != null) {
			colId.setCellValueFactory(c -> new SimpleStringProperty(
					c.getValue() != null ? String.valueOf(c.getValue().getIdentificador()) : ""));
		}
		if (colData != null) {
			colData.setCellValueFactory(c -> {
				LancamentoFinanceiro l = c.getValue();
				if (l == null || l.getDataEvento() == null) {
					return new SimpleStringProperty("-");
				}
				String texto = l.getDataEvento().format(formatoData);
				if (l instanceof Registro r && r.getHorario() != null) {
					texto += " " + r.getHorario().format(DateTimeFormatter.ofPattern("HH:mm"));
				}
				return new SimpleStringProperty(texto);
			});
		}
		if (colNatureza != null) {
			colNatureza.setCellValueFactory(c -> new SimpleStringProperty(formatarNatureza(c.getValue())));
		}
		if (colDescricao != null) {
			colDescricao.setCellValueFactory(c -> {
				String desc = c.getValue() != null ? c.getValue().getDescricao() : null;
				return new SimpleStringProperty(desc != null && !desc.isBlank() ? desc : "-");
			});
		}
		if (colConta != null) {
			colConta.setCellValueFactory(c -> new SimpleStringProperty(formatarContasVinculadas(c.getValue())));
		}
		if (colSituacao != null) {
			colSituacao.setCellValueFactory(c -> {
				String sit = c.getValue() != null && c.getValue().getSituacao() != null
						? c.getValue().getSituacao().toUpperCase()
						: "-";
				return new SimpleStringProperty(sit);
			});
			colSituacao.setCellFactory(col -> new TableCell<>() {
				@Override
				protected void updateItem(String item, boolean empty) {
					super.updateItem(item, empty);
					if (empty || item == null) {
						setText(null);
						setGraphic(null);
						setStyle("");
					} else {
						setText(item);
						if ("REALIZADO".equalsIgnoreCase(item)) {
							setStyle("-fx-text-fill: #15803D; -fx-font-weight: bold;");
						} else if ("PREVISTO".equalsIgnoreCase(item)) {
							setStyle("-fx-text-fill: #92400E; -fx-font-weight: bold;");
						} else {
							setStyle("-fx-text-fill: #64748B; -fx-font-weight: bold;");
						}
					}
				}
			});
		}
		if (colValor != null) {
			colValor.setCellValueFactory(c -> {
				LancamentoFinanceiro l = c.getValue();
				if (l == null || l.getValor() == null) {
					return new SimpleStringProperty("-");
				}
				String base = ResumoMensalDashboard.formatarMoeda(l.getValor());
				ContaBancaria contaFiltrada = comboFiltroConta != null ? comboFiltroConta.getValue() : null;
				if (contaFiltrada != null && controlador != null) {
					String sinal = controlador.obterSinalEfeitoNaConta(l, contaFiltrada);
					if (!sinal.isEmpty()) {
						return new SimpleStringProperty(sinal + " " + base);
					}
				}
				return new SimpleStringProperty(base);
			});
		}
	}

	private void aplicarFiltrosECarregarTabela() {
		if (controlador == null) {
			return;
		}
		PerfilDeUsuario perfil = Sessao.getInstancia().getPerfilAtivo();
		if (perfil != null) {
			perfil.carregarContasDoBanco();
			controlador.setContasReferencia(perfil.obterContas());
		}

		String filtroNatureza = converterFiltroNatureza(comboFiltroNatureza != null ? comboFiltroNatureza.getValue() : "Todos");
		YearMonth competencia = obterCompetenciaFiltro();
		ContaBancaria contaFiltro = comboFiltroConta != null ? comboFiltroConta.getValue() : null;

		if (labelCompetenciaAtual != null) {
			labelCompetenciaAtual.setText(competencia != null
					? "Competência: " + ResumoMensalDashboard.formatarCompetencia(competencia)
					: "Competência: Todos os Períodos");
		}

		ArrayList<LancamentoFinanceiro> resultado;
		if (contaFiltro != null) {
			ArrayList<LancamentoFinanceiro> daConta = botaoListarLancamentosFinanceiros(contaFiltro);
			resultado = new ArrayList<>();
			for (LancamentoFinanceiro item : daConta) {
				if (correspondeFiltro(item, filtroNatureza, competencia)) {
					resultado.add(item);
				}
			}
			this.lancamentosExibidos = resultado;
		} else {
			resultado = botaoListarLancamentosFinanceiros(filtroNatureza, competencia);
		}

		if (tabelaLancamentos != null) {
			tabelaLancamentos.setItems(FXCollections.observableArrayList(resultado));
			tabelaLancamentos.refresh();
		}
	}

	private boolean correspondeFiltro(LancamentoFinanceiro item, String filtroNatureza, YearMonth competencia) {
		if (item == null) {
			return false;
		}
		if (competencia != null && (item.getCompetencia() == null || !item.getCompetencia().equals(competencia))) {
			return false;
		}
		if (filtroNatureza == null || "todos".equalsIgnoreCase(filtroNatureza)) {
			return true;
		}
		if ("transferência interna".equalsIgnoreCase(filtroNatureza)) {
			return item instanceof TransferenciaInterna;
		}
		return item instanceof Registro r && filtroNatureza.equalsIgnoreCase(r.getNatureza());
	}

	private YearMonth obterCompetenciaFiltro() {
		if (comboMes == null || comboAno == null) {
			return YearMonth.now();
		}
		int idxMes = comboMes.getSelectionModel().getSelectedIndex();
		if (idxMes <= 0) {
			return null;
		}
		Integer ano = comboAno.getValue() != null ? comboAno.getValue() : YearMonth.now().getYear();
		return YearMonth.of(ano, idxMes);
	}

	private String converterFiltroNatureza(String rotulo) {
		if (rotulo == null || "Todos".equalsIgnoreCase(rotulo)) {
			return "todos";
		}
		return rotulo.trim().toLowerCase();
	}

	@FXML
	public void acaoAplicarFiltros() {
		aplicarFiltrosECarregarTabela();
	}

	@FXML
	public void acaoLimparFiltros() {
		this.contaPreSelecionada = null;
		if (comboFiltroNatureza != null) {
			comboFiltroNatureza.setValue("Todos");
		}
		if (comboFiltroConta != null) {
			comboFiltroConta.getSelectionModel().selectFirst();
		}
		if (comboMes != null) {
			comboMes.setValue(MESES_FILTRO[YearMonth.now().getMonthValue()]);
		}
		if (comboAno != null) {
			comboAno.setValue(YearMonth.now().getYear());
		}
		aplicarFiltrosECarregarTabela();
	}

	@FXML
	public void acaoNovoLancamento() {
		abrirModalERecarregar("/br/unesp/fct/sgfp/modal-escolher-lancamento.fxml", "SGFP - Novo Lançamento", null);
	}

	@FXML
	public void acaoVerDetalhes() {
		LancamentoFinanceiro selecionado = tabelaLancamentos != null ? tabelaLancamentos.getSelectionModel().getSelectedItem() : null;
		if (selecionado == null) {
			exibirBanner("Selecione um lançamento na tabela para visualizar os detalhes.", "banner-warning");
			return;
		}
		LancamentoFinanceiro det = botaoVisualizarDetalhes(selecionado.getIdentificador());
		if (det == null) {
			exibirBanner(mensagemErro != null ? mensagemErro : "Lançamento não encontrado.", "banner-error");
			return;
		}
		Alert info = new Alert(Alert.AlertType.INFORMATION);
		info.setTitle("Detalhes do Lançamento #" + det.getIdentificador());
		info.setHeaderText(formatarNatureza(det) + " — " + ResumoMensalDashboard.formatarMoeda(det.getValor()));
		info.setContentText(montarTextoDetalhes(det));
		info.showAndWait();
	}

	@FXML
	public void acaoEditarSelecionado() {
		LancamentoFinanceiro selecionado = tabelaLancamentos != null ? tabelaLancamentos.getSelectionModel().getSelectedItem() : null;
		if (selecionado == null) {
			exibirBanner("Selecione um lançamento na tabela para editar.", "banner-warning");
			return;
		}
		if (!LancamentoFinanceiro.ehMesCorrente(selecionado.getCompetencia())) {
			exibirBanner("Somente lançamentos do mês corrente podem ser editados.", "banner-warning");
			return;
		}
		if ("cancelado".equalsIgnoreCase(selecionado.getSituacao())) {
			exibirBanner("Lançamentos cancelados não podem ser editados.", "banner-warning");
			return;
		}
		if (selecionado instanceof Registro regRec && regRec.getIdRecorrencia() != null
				&& "previsto".equalsIgnoreCase(regRec.getSituacao())) {
			exibirBanner("Previsões originadas de recorrência mensal devem ser editadas na tela de Recorrências Mensais.", "banner-warning");
			return;
		}

		if (selecionado instanceof Registro reg) {
			abrirModalERecarregar("/br/unesp/fct/sgfp/modal-editar-registro.fxml",
					"SGFP - Editar Lançamento #" + reg.getIdentificador(),
					controller -> {
						if (controller instanceof TelaEditarRegistro telaEdit) {
							telaEdit.carregarRegistro(reg);
						}
					});
		} else if (selecionado instanceof TransferenciaInterna trans) {
			abrirModalERecarregar("/br/unesp/fct/sgfp/modal-editar-transferencia.fxml",
					"SGFP - Editar Transferência #" + trans.getIdentificador(),
					controller -> {
						if (controller instanceof TelaEditarTransferenciaInterna telaEditTransf) {
							telaEditTransf.carregarTransferencia(trans);
						}
					});
		} else {
			exibirBanner("Este tipo de lançamento possui fluxo próprio e não pode ser editado por esta tela.", "banner-warning");
		}
	}

	@FXML
	public void acaoConfirmarPrevisao() {
		LancamentoFinanceiro selecionado = tabelaLancamentos != null ? tabelaLancamentos.getSelectionModel().getSelectedItem() : null;
		if (selecionado == null) {
			exibirBanner("Selecione uma previsão pendente na tabela para confirmar sua realização.", "banner-warning");
			return;
		}
		controlador.selecionarPrevisaoPendente(selecionado);
		if (!"previsto".equalsIgnoreCase(selecionado.getSituacao())) {
			exibirBanner(mensagemErro != null ? mensagemErro : "Somente lançamentos previstos podem ser confirmados.", "banner-warning");
			return;
		}
		if (selecionado.getCompetencia() != null && selecionado.getCompetencia().isAfter(YearMonth.now())) {
			exibirBanner("Não é possível confirmar uma previsão de mês futuro. Aguarde o mês correspondente.", "banner-warning");
			return;
		}

		Dialog<ButtonType> dialog = new Dialog<>();
		dialog.setTitle("Confirmar Previsão #" + selecionado.getIdentificador());
		dialog.setHeaderText("Informe o valor efetivo e a data real de realização:");
		dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

		TextField campoVal = new TextField(selecionado.getValor().toPlainString().replace(".", ","));
		DatePicker pickerRealizacao = new DatePicker(LocalDate.now());
		VBox conteudo = new VBox(10.0,
				new Label("Valor Realizado (R$):"), campoVal,
				new Label("Data de Realização:"), pickerRealizacao);
		conteudo.setPadding(new Insets(12.0));
		dialog.getDialogPane().setContent(conteudo);

		Optional<ButtonType> escolha = dialog.showAndWait();
		if (escolha.isEmpty() || escolha.get() != ButtonType.OK) {
			return;
		}

		BigDecimal valorRealizado = ResumoMensalDashboard.parseValorMonetario(campoVal.getText());
		LocalDate dataRealizacao = pickerRealizacao.getValue();
		if (valorRealizado == null || dataRealizacao == null) {
			exibirBanner("Informe um valor monetário válido e a data de realização.", "banner-error");
			return;
		}

		if (controlador.confirmarPrevisao(selecionado.getIdentificador(), valorRealizado, dataRealizacao)) {
			aplicarFiltrosECarregarTabela();
			exibirBanner("Previsão confirmada e saldo da conta atualizado!", "banner-success");
		} else {
			exibirBanner(mensagemErro != null ? mensagemErro : "Não foi possível confirmar a previsão.", "banner-error");
		}
	}

	@FXML
	public void acaoExcluirSelecionado() {
		LancamentoFinanceiro selecionado = tabelaLancamentos != null ? tabelaLancamentos.getSelectionModel().getSelectedItem() : null;
		if (selecionado == null) {
			exibirBanner("Selecione um lançamento na tabela para excluir.", "banner-warning");
			return;
		}
		if (selecionado instanceof CompraEmCartao) {
			exibirBanner("Compras em cartão possuem fluxo próprio de cancelamento integral.", "banner-warning");
			return;
		}
		if (!LancamentoFinanceiro.ehMesCorrente(selecionado.getCompetencia())) {
			exibirBanner("Somente lançamentos do mês corrente podem ser excluídos.", "banner-warning");
			return;
		}
		if ("cancelado".equalsIgnoreCase(selecionado.getSituacao())) {
			exibirBanner("Lançamentos cancelados não podem ser excluídos e permanecem apenas para consulta.", "banner-warning");
			return;
		}
		controlador.selecionarLancamentoFinanceiro(selecionado.getIdentificador());
		Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
		confirm.setTitle("Confirmar Exclusão");
		confirm.setHeaderText("Excluir lançamento #" + selecionado.getIdentificador() + "?");
		confirm.setContentText("Deseja realmente excluir este lançamento ("
				+ formatarNatureza(selecionado) + " de "
				+ ResumoMensalDashboard.formatarMoeda(selecionado.getValor())
				+ ")? O saldo das contas impactadas será recalculado.");
		Optional<ButtonType> resposta = confirm.showAndWait();
		if (resposta.isEmpty() || resposta.get() != ButtonType.OK) {
			return;
		}

		if (controlador.excluirLancamentoFinanceiro(selecionado.getIdentificador())) {
			aplicarFiltrosECarregarTabela();
			exibirBanner("Lançamento excluído e saldos recalculados com sucesso!", "banner-success");
		} else {
			exibirBanner(mensagemErro != null ? mensagemErro : "Não foi possível excluir o lançamento.", "banner-error");
		}
	}

	@FXML
	public void acaoIrParaRecorrencias() {
		NavegadorCenas.irParaRecorrencias();
	}

	@FXML
	public void acaoVoltarPainel() {
		NavegadorCenas.irParaDashboard();
	}

	private void abrirModalERecarregar(String caminhoFxml, String titulo, java.util.function.Consumer<Object> configurador) {
		try {
			FXMLLoader loader = new FXMLLoader(getClass().getResource(caminhoFxml));
			Parent raiz = loader.load();
			if (configurador != null) {
				configurador.accept(loader.getController());
			}
			Stage stage = new Stage();
			stage.setTitle(titulo);
			stage.initModality(Modality.WINDOW_MODAL);
			if (tabelaLancamentos != null && tabelaLancamentos.getScene() != null) {
				stage.initOwner(tabelaLancamentos.getScene().getWindow());
			}
			stage.setScene(new Scene(raiz));
			stage.centerOnScreen();
			stage.showAndWait();

			recarregarFiltroContas();
			aplicarFiltrosECarregarTabela();
		} catch (IOException e) {
			System.getLogger(TelaLancamentosFinanceiros.class.getName())
					.log(System.Logger.Level.ERROR, "Erro ao abrir modal [" + caminhoFxml + "]", e);
		}
	}

	private String formatarNatureza(LancamentoFinanceiro l) {
		if (l == null) {
			return "-";
		}
		if (l instanceof TransferenciaInterna) {
			return "Transferência Interna";
		}
		if (l instanceof CompraEmCartao) {
			return "Compra em Cartão";
		}
		if ("receita".equalsIgnoreCase(l.getNatureza())) {
			return "Receita";
		}
		if ("despesa".equalsIgnoreCase(l.getNatureza())) {
			return "Despesa";
		}
		return l.getNatureza() != null ? l.getNatureza() : "-";
	}

	private String formatarContasVinculadas(LancamentoFinanceiro l) {
		if (l instanceof Registro r) {
			return ResumoMensalDashboard.formatarContaIdentificada(r.getConta());
		}
		if (l instanceof TransferenciaInterna t) {
			return ResumoMensalDashboard.formatarContaIdentificada(t.getContaOrigem())
					+ " → " + ResumoMensalDashboard.formatarContaIdentificada(t.getContaDestino());
		}
		if (l instanceof CompraEmCartao c && c.getCartao() != null) {
			String digitos = c.getCartao().getQuatroUltimosDigitos() != null ? c.getCartao().getQuatroUltimosDigitos() : "****";
			return c.getCartao().getNome() + " (•••• " + digitos + ")";
		}
		return "-";
	}

	private String montarTextoDetalhes(LancamentoFinanceiro det) {
		StringBuilder sb = new StringBuilder();
		sb.append("Identificador: #").append(det.getIdentificador()).append("\n");
		sb.append("Natureza: ").append(formatarNatureza(det)).append("\n");
		sb.append("Situação: ").append(det.getSituacao() != null ? det.getSituacao() : "-").append("\n");
		sb.append("Valor: ").append(ResumoMensalDashboard.formatarMoeda(det.getValor())).append("\n");
		sb.append("Competência: ").append(ResumoMensalDashboard.formatarCompetencia(det.getCompetencia())).append("\n");
		if (det.getDataEvento() != null) {
			sb.append("Data: ").append(det.getDataEvento().format(formatoData)).append("\n");
		}
		if (det instanceof Registro r) {
			if (r.getHorario() != null) {
				sb.append("Horário: ").append(r.getHorario().format(DateTimeFormatter.ofPattern("HH:mm"))).append("\n");
			}
			sb.append("Conta: ").append(ResumoMensalDashboard.formatarContaIdentificada(r.getConta())).append("\n");
		} else if (det instanceof TransferenciaInterna t) {
			sb.append("Origem: ").append(ResumoMensalDashboard.formatarContaIdentificada(t.getContaOrigem())).append("\n");
			sb.append("Destino: ").append(ResumoMensalDashboard.formatarContaIdentificada(t.getContaDestino())).append("\n");
		} else if (det instanceof CompraEmCartao c && c.getCartao() != null) {
			sb.append("Cartão: ").append(c.getCartao().getNome())
					.append(" (•••• ").append(c.getCartao().getQuatroUltimosDigitos()).append(")\n");
			sb.append("Parcelas: ").append(c.getQuantidadeDeParcelas()).append("x\n");
		}
		if (det.getDescricao() != null && !det.getDescricao().isBlank()) {
			sb.append("Descrição: ").append(det.getDescricao()).append("\n");
		}
		return sb.toString();
	}

	private void exibirBanner(String mensagem, String classeEstilo) {
		if (labelFeedback == null) {
			return;
		}
		labelFeedback.getStyleClass().removeAll("banner-success", "banner-error", "banner-warning", "banner-info");
		labelFeedback.getStyleClass().add(classeEstilo);
		labelFeedback.setText(mensagem);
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
		if (labelFeedback != null) {
			exibirBanner(mensagem, "banner-error");
		}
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
