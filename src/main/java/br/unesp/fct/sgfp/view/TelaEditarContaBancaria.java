package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.Poupanca;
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
import java.util.Locale;

/**
 * Tela de Edição de Conta Bancária derivada do Astah (Seção 3.1.3).
 */
public class TelaEditarContaBancaria {

	private ControladorContaBancaria controlador;
	private ContaBancaria contaCarregada;
	private int identificadorContaEditada = -1;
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

	// Campos de formulário para edição (e compatibilidade headless com testes unitários)
	private String nomeDaContaBancaria;
	private String tipo;
	private BigDecimal saldo;
	private Date dataDeReferencia;
	private String nomeDoBanco;
	private String numeroDaAgencia;
	private String numeroDaConta;

	public TelaEditarContaBancaria() {
		this.controlador = new ControladorContaBancaria();
		this.controlador.setTelaEditarContaBancaria(this);
	}

	public TelaEditarContaBancaria(ControladorContaBancaria controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaEditarContaBancaria(this);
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

			// Alterna visibilidade dos dados bancários (RN02/RN03)
			comboTipo.valueProperty().addListener((obs, antigo, novo) -> {
				if (boxDadosBancarios != null) {
					boolean ehCarteira = "Carteira de Dinheiro".equalsIgnoreCase(novo);
					boxDadosBancarios.setVisible(!ehCarteira);
					boxDadosBancarios.setManaged(!ehCarteira);
				}
			});
		}

		if (pickerData != null && pickerData.getValue() == null) {
			pickerData.setValue(LocalDate.now());
		}
	}

	public void preencherCamposParaEdicao(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		this.nomeDaContaBancaria = nomeDaContaBancaria;
		this.tipo = tipo;
		this.saldo = saldo;
		this.dataDeReferencia = dataDeReferencia;
		this.nomeDoBanco = nomeDoBanco;
		this.numeroDaAgencia = numeroDaAgencia;
		this.numeroDaConta = numeroDaConta;
	}

	public void preencherCamposParaEdicao(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		this.nomeDaContaBancaria = nomeDaContaBancaria;
		this.tipo = tipo;
		this.saldo = saldo;
		this.dataDeReferencia = dataDeReferencia;
		this.nomeDoBanco = null;
		this.numeroDaAgencia = null;
		this.numeroDaConta = null;
	}

	public ContaBancaria getContaCarregada() {
		return contaCarregada;
	}

	public String getMensagemErro() {
		return labelErro != null ? labelErro.getText() : mensagemErro;
	}

	public boolean isConfirmado() {
		return confirmado;
	}

	public void setIdentificadorContaEditada(int identificadorContaEditada) {
		this.identificadorContaEditada = identificadorContaEditada;
	}

	/**
	 * Solicita os dados atuais da conta para pré-carregar na tela de edição (RF3.3).
	 */
	public void editarContaBancaria(String nomeDaContaBancaria) {
		editarContaBancaria(nomeDaContaBancaria, -1);
	}

	public void editarContaBancaria(String nomeDaContaBancaria, int identificador) {
		this.nomeDaContaBancaria = nomeDaContaBancaria;
		this.identificadorContaEditada = identificador;
		if (controlador == null) {
			controlador = new ControladorContaBancaria();
			controlador.setTelaEditarContaBancaria(this);
		}
		controlador.obterConta(nomeDaContaBancaria, identificador);
	}

	/**
	 * Carrega os dados da conta na interface.
	 */
	public void exibirContaBancaria(ContaBancaria conta) {
		this.contaCarregada = conta;
		if (conta != null && conta.getIdentificador() > 0) {
			this.identificadorContaEditada = conta.getIdentificador();
		}

		if (campoNome != null && conta != null) {
			campoNome.setText(conta.getNomeDaContaBancaria());
			this.nomeDaContaBancaria = conta.getNomeDaContaBancaria();

			if (comboTipo != null) {
				String t = conta.getTipo();
				if ("conta corrente".equalsIgnoreCase(t)) {
					comboTipo.setValue("Conta Corrente");
				} else if ("poupanca".equalsIgnoreCase(t) || "poupança".equalsIgnoreCase(t)) {
					comboTipo.setValue("Poupança");
				} else {
					comboTipo.setValue("Carteira de Dinheiro");
				}
			}

			if (campoSaldo != null) {
				BigDecimal s = conta.getSaldo();
				campoSaldo.setText(s != null ? String.format(Locale.US, "%.2f", s) : "0.00");
			}

			if (pickerData != null && conta.getDataDeReferencia() != null) {
				pickerData.setValue(conta.getDataDeReferencia().toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
			}

			if (conta instanceof ContaCorrente cc) {
				if (campoBanco != null) campoBanco.setText(cc.getNomeDoBanco());
				if (campoAgencia != null) campoAgencia.setText(cc.getNumeroDaAgencia());
				if (campoNumeroConta != null) campoNumeroConta.setText(cc.getNumeroDaConta());
			} else if (conta instanceof Poupanca cp) {
				if (campoBanco != null) campoBanco.setText(cp.getNomeDoBanco());
				if (campoAgencia != null) campoAgencia.setText(cp.getNumeroDaAgencia());
				if (campoNumeroConta != null) campoNumeroConta.setText(cp.getNumeroDaConta());
			} else {
				if (campoBanco != null) campoBanco.clear();
				if (campoAgencia != null) campoAgencia.clear();
				if (campoNumeroConta != null) campoNumeroConta.clear();
			}
		}
	}

	@FXML
	public void botaoSalvar() {
		editarContaBancaria();
	}

	/**
	 * Ação acionada pelo Usuário para submeter as alterações cadastrais da conta (RF3.3).
	 */
	@FXML
	public void editarContaBancaria() {
		if (controlador == null) {
			controlador = new ControladorContaBancaria();
			controlador.setTelaEditarContaBancaria(this);
		}

		if (campoNome != null && comboTipo != null) {
			extrairValoresInterface();
		}

		if (tipo != null && tipo.equalsIgnoreCase("carteira de dinheiro")) {
			controlador.atualizarContaBancaria(identificadorContaEditada, nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
		} else {
			controlador.atualizarContaBancaria(identificadorContaEditada, nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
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
	 * Exibe mensagem de confirmação após atualização da conta com sucesso.
	 */
	public void exibirMensagemConfirmacao() {
		this.confirmado = true;
		this.mensagemErro = null;
		if (labelErro != null) {
			labelErro.getStyleClass().removeAll("banner-error");
			if (!labelErro.getStyleClass().contains("banner-success")) {
				labelErro.getStyleClass().add("banner-success");
			}
			labelErro.setText("Conta atualizada com sucesso!");
		}
	}

}
