package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorPerfil;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Sessao;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

/**
 * Classe de apresentação TelaEditarPerfil derivada do Astah (DCD e Colaboração).
 * Suporta confirmação da senha atual e alteração isolada de nome ou senha (RF1.6).
 */
public class TelaEditarPerfil {

	@FXML
	private PasswordField campoSenhaAtual;

	@FXML
	private TextField campoNome;

	@FXML
	private PasswordField campoSenha;

	@FXML
	private PasswordField campoConfirmacaoSenha;

	@FXML
	private Label labelMensagem;

	private ControladorPerfil controlador;
	private String senhaAtualEntrada;
	private String nomeEntrada;
	private String senhaEntrada;
	private String confirmacaoEntrada;
	private String mensagem;

	public TelaEditarPerfil() {
		this.controlador = new ControladorPerfil();
	}

	public TelaEditarPerfil(ControladorPerfil controlador) {
		this.controlador = controlador;
	}

	@FXML
	public void initialize() {
		if (campoNome != null && Sessao.getInstancia().isAutenticado()) {
			PerfilDeUsuario ativo = Sessao.getInstancia().getPerfilAtivo();
			if (ativo != null && ativo.getNome() != null) {
				campoNome.setText(ativo.getNome());
			}
		}
	}

	public void preencherCampos(String nome, String senha, String confirmacao) {
		preencherCampos("", nome, senha, confirmacao);
	}

	public void preencherCampos(String senhaAtual, String nome, String senha, String confirmacao) {
		this.senhaAtualEntrada = senhaAtual;
		this.nomeEntrada = nome;
		this.senhaEntrada = senha;
		this.confirmacaoEntrada = confirmacao;
	}

	public String getMensagem() {
		return labelMensagem != null ? labelMensagem.getText() : this.mensagem;
	}

	public void exibirMensagemErro(String mensagem) {
		this.mensagem = mensagem;
		if (labelMensagem != null) {
			labelMensagem.getStyleClass().removeAll("banner-success", "banner-info");
			if (!labelMensagem.getStyleClass().contains("banner-error")) {
				labelMensagem.getStyleClass().add("banner-error");
			}
			labelMensagem.setText(this.mensagem);
			labelMensagem.setVisible(true);
			labelMensagem.setManaged(true);
		}
	}

	/**
	 * Ação de edição acionada pelo usuário na tela (RF1.6).
	 */
	@FXML
	public void botaoEditar() {
		String senhaAtual = (campoSenhaAtual != null && campoSenhaAtual.getText() != null) ? campoSenhaAtual.getText() : (senhaAtualEntrada != null ? senhaAtualEntrada : "");
		String nomeDigitado = (campoNome != null && campoNome.getText() != null) ? campoNome.getText().trim() : (nomeEntrada != null ? nomeEntrada.trim() : "");
		String novaSenha = (campoSenha != null && campoSenha.getText() != null) ? campoSenha.getText() : (senhaEntrada != null ? senhaEntrada : "");
		String confirmacao = (campoConfirmacaoSenha != null && campoConfirmacaoSenha.getText() != null) ? campoConfirmacaoSenha.getText() : (confirmacaoEntrada != null ? confirmacaoEntrada : "");

		if (controlador == null) {
			controlador = new ControladorPerfil();
		}

		PerfilDeUsuario ativo = Sessao.getInstancia().getPerfilAtivo();
		if (ativo == null || !Sessao.getInstancia().isAutenticado()) {
			exibirMensagemErro("É necessário estar autenticado para editar o perfil.");
			return;
		}

		// RF1.6: confirmação obrigatória mediante senha atual
		if (senhaAtual.isEmpty()) {
			exibirMensagemErro("Informe sua senha atual para confirmar as alterações.");
			return;
		}
		if (!controlador.confirmarSenhaAtual(senhaAtual)) {
			exibirMensagemErro("Senha atual incorreta.");
			return;
		}

		// RF1.6: usuário pode alterar apenas o nome, apenas a senha ou ambos
		String nomeFinal = nomeDigitado.isEmpty() ? ativo.getNome() : nomeDigitado;
		if (!nomeDigitado.isEmpty()) {
			if (nomeFinal.contains(" ")) {
				exibirMensagemErro("O nome de usuário não pode conter espaços.");
				return;
			}
			if (!nomeFinal.matches("^[a-zA-ZÀ-ÿ]+$")) {
				exibirMensagemErro("O nome de usuário deve conter apenas letras, sem números ou símbolos.");
				return;
			}
			if (nomeFinal.length() < 4 || nomeFinal.length() > 18) {
				exibirMensagemErro("O nome de usuário deve ter entre 4 e 18 letras.");
				return;
			}
		}

		String senhaFinal;
		if (novaSenha.isEmpty() && confirmacao.isEmpty()) {
			senhaFinal = senhaAtual;
		} else {
			if (novaSenha.isEmpty()) {
				exibirMensagemErro("Informe a nova senha de acesso (4 a 18 caracteres).");
				return;
			}
			if (novaSenha.contains(" ")) {
				exibirMensagemErro("A nova senha não pode conter espaços.");
				return;
			}
			if (novaSenha.length() < 4 || novaSenha.length() > 18) {
				exibirMensagemErro("A nova senha deve ter entre 4 e 18 caracteres.");
				return;
			}
			if (confirmacao.isEmpty()) {
				exibirMensagemErro("Preencha o campo de confirmação da nova senha.");
				return;
			}
			if (!novaSenha.equals(confirmacao)) {
				exibirMensagemErro("A confirmação da nova senha não confere com a senha digitada.");
				return;
			}
			senhaFinal = novaSenha;
		}

		if (nomeFinal.equals(ativo.getNome()) && novaSenha.isEmpty()) {
			exibirMensagemErro("Altere o nome ou informe uma nova senha para salvar.");
			return;
		}

		controlador.setTelaEditarPerfil(this);
		boolean verificar = controlador.editarPerfil(nomeFinal, senhaFinal, senhaAtual);

		if (verificar) {
			this.mensagem = "Perfil atualizado com sucesso!";
			if (labelMensagem != null) {
				labelMensagem.getStyleClass().removeAll("banner-error", "banner-info");
				if (!labelMensagem.getStyleClass().contains("banner-success")) {
					labelMensagem.getStyleClass().add("banner-success");
				}
				labelMensagem.setText(this.mensagem);
				labelMensagem.setVisible(true);
				labelMensagem.setManaged(true);
			}
			fecharJanela();
		} else {
			if (this.mensagem == null || this.mensagem.isEmpty() || this.mensagem.equals("Perfil atualizado com sucesso!")) {
				falhaDeEdicao();
			}
		}
	}

	/**
	 * Exibe mensagem de erro quando as credenciais não atenderem aos critérios.
	 */
	public void falhaDeEdicao() {
		this.mensagem = "Falha na edição: dados inválidos.";
		if (labelMensagem != null) {
			labelMensagem.getStyleClass().removeAll("banner-success", "banner-info");
			if (!labelMensagem.getStyleClass().contains("banner-error")) {
				labelMensagem.getStyleClass().add("banner-error");
			}
			labelMensagem.setText(this.mensagem);
			labelMensagem.setVisible(true);
			labelMensagem.setManaged(true);
		}
	}

	@FXML
	public void botaoCancelar() {
		if (campoSenhaAtual != null) campoSenhaAtual.clear();
		if (campoNome != null) campoNome.clear();
		if (campoSenha != null) campoSenha.clear();
		if (campoConfirmacaoSenha != null) campoConfirmacaoSenha.clear();
		fecharJanela();
	}

	private void fecharJanela() {
		if (campoNome != null && campoNome.getScene() != null && campoNome.getScene().getWindow() != null) {
			Stage stage = (Stage) campoNome.getScene().getWindow();
			stage.close();
		}
	}

}
