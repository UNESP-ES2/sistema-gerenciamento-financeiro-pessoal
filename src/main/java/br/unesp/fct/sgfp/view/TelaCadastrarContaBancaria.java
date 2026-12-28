package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

/**
 * Tela e Controlador FXML de cadastro de novas contas bancárias e carteiras (RF3.1, RN02, RN03, RN04, RNF4.1).
 */
public class TelaCadastrarContaBancaria {

	private ControladorContaBancaria controlador;
	private String mensagemErro;
	private boolean confirmado = false;

	// Injeções FXML
	@FXML
	private TextField campoNome;

	@FXML
	private ComboBox<String> comboTipo;

	@FXML
	private TextField campoSaldo;

	@FXML
	private DatePicker pickerData;

	@FXML
	private VBox boxDadosBancarios;

	@FXML
	private TextField campoBanco;

	@FXML
	private TextField campoAgencia;

	@FXML
	private TextField campoNumeroConta;

	@FXML
	private Label labelErro;

	// Campos de entrada para compatibilidade headless com os testes unitários
	private String nomeDaContaBancaria;
	private String tipo;
	private BigDecimal saldo;
	private Date dataDeReferencia;
	private String nomeDoBanco;
	private String numeroDaAgencia;
	private String numeroDaConta;

	public TelaCadastrarContaBancaria() {
		this.controlador = new ControladorContaBancaria();
		this.controlador.setTelaCadastrarContaBancaria(this);
	}

	public TelaCadastrarContaBancaria(ControladorContaBancaria controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaCadastrarContaBancaria(this);
		}
	}

	@FXML
	public void initialize() {
		if (comboTipo != null) {
			comboTipo.setItems(FXCollections.observableArrayList(
					"Conta Corrente",
					"Poupança",
					"Carteira de Dinheiro"
			));
			comboTipo.getSelectionModel().selectFirst();

			// Alterna visibilidade dos dados bancários (RN02/RN03)
			comboTipo.valueProperty().addListener((obs, antigo, novo) -> {
				if (boxDadosBancarios != null) {
					boolean ehCarteira = "Carteira de Dinheiro".equalsIgnoreCase(novo);
					boxDadosBancarios.setVisible(!ehCarteira);
					boxDadosBancarios.setManaged(!ehCarteira);
				}
			});
		}

		if (pickerData != null) {
			pickerData.setValue(LocalDate.now());
		}
	}

	public void preencherCampos(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		this.nomeDaContaBancaria = nomeDaContaBancaria;
		this.tipo = tipo;
		this.saldo = saldo;
		this.dataDeReferencia = dataDeReferencia;
		this.nomeDoBanco = nomeDoBanco;
		this.numeroDaAgencia = numeroDaAgencia;
		this.numeroDaConta = numeroDaConta;
	}

	public void preencherCampos(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		this.nomeDaContaBancaria = nomeDaContaBancaria;
		this.tipo = tipo;
		this.saldo = saldo;
		this.dataDeReferencia = dataDeReferencia;
		this.nomeDoBanco = null;
		this.numeroDaAgencia = null;
		this.numeroDaConta = null;
	}

	public String getMensagemErro() {
		return labelErro != null ? labelErro.getText() : mensagemErro;
	}

	public boolean isConfirmado() {
		return confirmado;
	}

	/**
	 * Ação de cadastro disparada pelo Usuário na tela ou teste.
	 * Delega para o ControladorContaBancaria conforme o tipo da conta (RF3.1).
	 */
	@FXML
	public void cadastrarContaBancaria() {
		if (controlador == null) {
			controlador = new ControladorContaBancaria();
			controlador.setTelaCadastrarContaBancaria(this);
		}

		// Se executado em interface gráfica com FXML conectado
		if (campoNome != null && comboTipo != null) {
			extrairValoresInterface();
		}

		if (tipo != null && tipo.equalsIgnoreCase("carteira de dinheiro")) {
			controlador.cadastrarContaBancaria(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
		} else {
			controlador.cadastrarContaBancaria(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
		}

		if (confirmado && campoNome != null && campoNome.getScene() != null && campoNome.getScene().getWindow() != null) {
			((Stage) campoNome.getScene().getWindow()).close();
		}
	}

	private void extrairValoresInterface() {
		this.nomeDaContaBancaria = campoNome.getText() != null ? campoNome.getText().trim() : "";
		String tipoSelecionado = comboTipo.getValue();
		if ("Conta Corrente".equalsIgnoreCase(tipoSelecionado)) {
			this.tipo = "conta corrente";
		} else if ("Poupança".equalsIgnoreCase(tipoSelecionado)) {
			this.tipo = "poupanca";
		} else {
			this.tipo = "carteira de dinheiro";
		}

		String saldoTexto = campoSaldo != null && campoSaldo.getText() != null ? campoSaldo.getText().trim() : "";
		if (saldoTexto.isEmpty()) {
			this.saldo = BigDecimal.ZERO;
		} else {
			try {
				this.saldo = new BigDecimal(saldoTexto.replace(",", "."));
			} catch (NumberFormatException e) {
				this.saldo = null;
			}
		}

		if (pickerData != null && pickerData.getValue() != null) {
			this.dataDeReferencia = Date.from(pickerData.getValue().atStartOfDay(ZoneId.systemDefault()).toInstant());
		} else {
			this.dataDeReferencia = new Date();
		}

		if ("carteira de dinheiro".equalsIgnoreCase(this.tipo)) {
			this.nomeDoBanco = null;
			this.numeroDaAgencia = null;
			this.numeroDaConta = null;
		} else {
			this.nomeDoBanco = campoBanco != null && campoBanco.getText() != null ? campoBanco.getText().trim() : "";
			this.numeroDaAgencia = campoAgencia != null && campoAgencia.getText() != null ? campoAgencia.getText().trim() : "";
			this.numeroDaConta = campoNumeroConta != null && campoNumeroConta.getText() != null ? campoNumeroConta.getText().trim() : "";
		}
	}

	@FXML
	public void botaoCancelar() {
		if (campoNome != null && campoNome.getScene() != null && campoNome.getScene().getWindow() != null) {
			((Stage) campoNome.getScene().getWindow()).close();
		}
	}

	/**
	 * Exibe mensagem de erro na tela quando os dados informados forem inválidos.
	 */
	public void exibirMensagemErro(String mensagem) {
		this.mensagemErro = mensagem;
		this.confirmado = false;
		if (labelErro != null) {
			labelErro.getStyleClass().removeAll("banner-success");
			if (!labelErro.getStyleClass().contains("banner-error")) {
				labelErro.getStyleClass().add("banner-error");
			}
			labelErro.setText(mensagem);
		}
	}

	/**
	 * Exibe mensagem de confirmação após cadastro da conta com sucesso.
	 */
	public void exibirMensagemConfirmacao() {
		this.confirmado = true;
		this.mensagemErro = null;
		if (labelErro != null) {
			labelErro.getStyleClass().removeAll("banner-error");
			if (!labelErro.getStyleClass().contains("banner-success")) {
				labelErro.getStyleClass().add("banner-success");
			}
			labelErro.setText("Conta cadastrada com sucesso!");
		}
	}

}
